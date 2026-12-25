// Extra build configuration for the GTNH/RFG build.
//
// Test harness:
//   - JUnit 4 + Mockito 4 unit tests in src/test (Java 8 launcher, matching the mod's target bytecode)
//   - JaCoCo coverage report + a regression floor (currently 0 because the project is still a skeleton)
//   - A non-shipped in-game test mod in src/gameTest, loaded only by the gameTest* run tasks
//   - A dev-only smoke-test hook (system property gated) so CI can boot a real client/server and exit
//
// This mirrors the setup in MrFuzzihead/PeripheralsPlusPlus, minus the embedded-library and
// modern-JVM pieces that this mod does not need yet.

import java.math.BigDecimal

import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

// ---------------------------------------------------------------------------------------------------------
// Unit tests + coverage
// ---------------------------------------------------------------------------------------------------------

apply(plugin = "jacoco")

project.extensions.configure(JacocoPluginExtension::class.java) {
    toolVersion = "0.8.16"
}

tasks.withType<Test>().configureEach {
    extensions.configure(JacocoTaskExtension::class.java) {
        isEnabled = true
    }
    // The mod targets Java 8 bytecode; run the suite on the same JVM generation the mod supports.
    // Mockito 4's inline mock maker also behaves best there.
    javaLauncher.set(
        project.extensions.getByType(JavaToolchainService::class.java).launcherFor {
            languageVersion.set(JavaLanguageVersion.of(8))
        }
    )
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// Tests need the compileOnly dependencies too: production classes reference Minecraft/Forge types.
val mainSourceSet = project.extensions.getByType(SourceSetContainer::class.java).getByName("main")
configurations.named("testCompileClasspath") {
    extendsFrom(configurations.named("compileOnly").get())
}
configurations.named("testRuntimeClasspath") {
    extendsFrom(configurations.named("compileOnly").get())
}

// Only the unit test run feeds the report. In a Forge 1.7.10 dev launch the LaunchClassLoader rewrites
// every class through ASM, so in-game execution data cannot be matched to the on-disk class files.
// The game-test agent is therefore not attached yet; this report is the honest headless number.
val jacocoExecFiles = project.files(project.layout.buildDirectory.file("jacoco/test.exec"))

fun jacocoClassDirs() = project.files(mainSourceSet.output.classesDirs).asFileTree.matching {
    exclude(
        "com/mrfuzzihead/fuzziweatherplus/Tags.class",
        "com/mrfuzzihead/fuzziweatherplus/client/**",
        "com/mrfuzzihead/fuzziweatherplus/mixins/**",
        "com/mrfuzzihead/fuzziweatherplus/SmokeTestHook.class"
    )
}

tasks.named<JacocoReport>("jacocoTestReport") {
    group = "verification"
    description = "Generates HTML and XML JaCoCo coverage reports from the unit test run"
    dependsOn(tasks.named("test"))

    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }

    classDirectories.setFrom(jacocoClassDirs())
    sourceDirectories.setFrom(mainSourceSet.allJava.srcDirs)
    executionData.setFrom(jacocoExecFiles)
}

tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    group = "verification"
    description = "Fails the build when unit test coverage drops below the configured floor"
    dependsOn(tasks.named("test"))

    classDirectories.setFrom(jacocoClassDirs())
    sourceDirectories.setFrom(mainSourceSet.allJava.srcDirs)
    executionData.setFrom(jacocoExecFiles)

    violationRules {
        rule {
            // Skeleton baseline. Raise this as the first real subsystems land; the point is to make
            // coverage a ratchet, not a vanity number.
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = BigDecimal("0.00")
            }
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = BigDecimal("0.00")
            }
        }
    }
}

tasks.named("check").configure {
    dependsOn(tasks.named("jacocoTestCoverageVerification"))
}

val weatherLab = tasks.register<JavaExec>("weatherLab") {
    group = "verification"
    description = "Runs the headless multi-storm field/lifecycle trace lab"
    dependsOn(tasks.named("testClasses"))
    classpath = project.extensions.getByType(SourceSetContainer::class.java).getByName("test").runtimeClasspath
    mainClass.set("com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherLab")
}

val weatherReport = tasks.register<JavaExec>("weatherReport") {
    group = "verification"
    description = "Generates deterministic text/CSV/JSON weather reports without booting Minecraft"
    dependsOn(tasks.named("testClasses"))
    classpath = project.extensions.getByType(SourceSetContainer::class.java).getByName("test").runtimeClasspath
    mainClass.set("com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReportCli")
}

val weatherApp = tasks.register<JavaExec>("weatherApp") {
    group = "verification"
    description = "Runs the Minecraft-agnostic headless weather app/dashboard smoke scenario"
    dependsOn(tasks.named("testClasses"))
    classpath = project.extensions.getByType(SourceSetContainer::class.java).getByName("test").runtimeClasspath
    mainClass.set("com.mrfuzzihead.fuzziweatherplus.weather.app.WeatherApp")
    args(
        "--preset=smoke",
        "--duration=120",
        "--step=1",
        "--format=all",
        "--output=build/reports/weather-app/smoke")
}

// ---------------------------------------------------------------------------------------------------------
// In-game test mod (never shipped)
// ---------------------------------------------------------------------------------------------------------

val gameTestSourceSet = project.extensions.getByType(SourceSetContainer::class.java).create("gameTest")

configurations.getByName(gameTestSourceSet.compileClasspathConfigurationName)
    .extendsFrom(configurations.getByName("compileClasspath"))
configurations.getByName(gameTestSourceSet.runtimeClasspathConfigurationName)
    .extendsFrom(configurations.getByName("runtimeClasspath"))
gameTestSourceSet.compileClasspath += mainSourceSet.output
gameTestSourceSet.compileClasspath += mainSourceSet.compileClasspath
gameTestSourceSet.runtimeClasspath += mainSourceSet.output
gameTestSourceSet.runtimeClasspath += mainSourceSet.runtimeClasspath

// The game-test mod is plain Java 8. Leaving Jabel's compiler plugin on this source set's classpath
// makes javac auto-load it through ServiceLoader, which then wants ByteBuddy's agent (not present here).
gameTestSourceSet.compileClasspath = gameTestSourceSet.compileClasspath
    .filter { !it.name.contains("jabel") }

val isGameTestRun = project.hasProperty("gameTest") ||
    gradle.startParameter.taskNames.any { it.contains("gameTestServer") || it.contains("gameTestClient") }
val isClientWorldTest = gradle.startParameter.taskNames.any { it.contains("gameTestClientWorld") }

// A dedicated server refuses to boot without the EULA. The run directory is git-ignored, so create
// the file here for the automated runs rather than asking every developer/CI job to do it by hand.
// Keep the path inside the task configuration closure: a top-level script variable captured by a task
// action is not configuration-cache serializable.
if (isGameTestRun || project.hasProperty("smokeTest")) {
    val prepareServerEula = tasks.register("prepareServerEula") {
        val eula = layout.projectDirectory.file("run/server/eula.txt")
        outputs.file(eula)
        doLast {
            val file = eula.asFile
            file.parentFile.mkdirs()
            file.writeText("eula=true")
        }
    }

    tasks.withType<JavaExec>().configureEach {
        if (name.startsWith("runServer")) dependsOn(prepareServerEula)
    }
}

if (isGameTestRun) {
    tasks.withType<JavaExec>().configureEach {
        if (name.startsWith("runServer") || name.startsWith("runClient")) {
            classpath += gameTestSourceSet.output
            systemProperty("fuzziweatherplus.gameTest", "true")
            if (isClientWorldTest) systemProperty("fuzziweatherplus.gameTest.world", "true")
            // A reused dev world may reference blocks from mods that are no longer installed; the game
            // test is not about that, so answer FML's "continue anyway?" prompt up front.
            systemProperty("fml.queryResult", "confirm")
        }
    }
}

tasks.named("check").configure {
    dependsOn(gameTestSourceSet.classesTaskName)
}

tasks.register("gameTestServer") {
    group = "verification"
    description = "Boots a dedicated server, runs the in-game game test mod, and exits with its result"
    if (tasks.names.contains("runServer")) dependsOn(tasks.named("runServer"))
}

tasks.register("gameTestClient") {
    group = "verification"
    description = "Boots the client, runs the client-side game test mod, and exits with its result"
    if (tasks.names.contains("runClient")) dependsOn(tasks.named("runClient"))
}

tasks.register("gameTestClientWorld") {
    group = "verification"
    description = "Boots an integrated client world, runs the localized-weather sync/render dry run, and exits"
    if (tasks.names.contains("runClient")) dependsOn(tasks.named("runClient"))
}

// ---------------------------------------------------------------------------------------------------------
// Headless smoke test
// ---------------------------------------------------------------------------------------------------------
// `./gradlew runServer -PsmokeTest` / `runClient -PsmokeTest` makes the game exit itself once FML has
// finished loading (server: once the overworld loads), so CI can boot a real game without an operator.
if (project.hasProperty("smokeTest")) {
    val smokeTestDelay = (findProperty("smokeTestDelay") as String?) ?: "2000"
    tasks.withType<JavaExec>().configureEach {
        if (name.startsWith("runClient") || name.startsWith("runServer")) {
            systemProperty("fuzziweatherplus.smokeTest", "true")
            systemProperty("fuzziweatherplus.smokeTest.delay", smokeTestDelay)
        }
    }
}
