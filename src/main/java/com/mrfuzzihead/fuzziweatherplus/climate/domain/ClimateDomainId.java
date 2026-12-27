package com.mrfuzzihead.fuzziweatherplus.climate.domain;

/** Immutable multi-dimension/domain identity for M6.3f chunk-aware climate domains. */
public final class ClimateDomainId {

    public final int dimensionId;
    public final String domainKey;

    public ClimateDomainId(int dimensionId, String domainKey) {
        this.dimensionId = dimensionId;
        String key = domainKey == null || domainKey.isEmpty() ? "default" : domainKey;
        this.domainKey = key.length() > 64 ? key.substring(0, 64) : key;
    }

    public static ClimateDomainId of(int dimensionId) {
        return new ClimateDomainId(dimensionId, "dimension-" + dimensionId);
    }

    public String key() {
        return dimensionId + ":" + domainKey;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ClimateDomainId)) return false;
        ClimateDomainId o = (ClimateDomainId) other;
        return dimensionId == o.dimensionId && domainKey.equals(o.domainKey);
    }

    @Override
    public int hashCode() {
        return 31 * dimensionId + domainKey.hashCode();
    }

    @Override
    public String toString() {
        return key();
    }
}
