package com.example.um_ecocommute.emissions;

import java.util.Objects;

/**
 * Represents a versioned reference emission factor for a specific transport mode.
 * Conforms to the data contract in docs/data-model.md and emissionFactors collection.
 */
public class EmissionFactor {
    private final String mode;
    private final String version;
    private final double valueKgCo2ePerKm;
    private final String unit;
    private final String boundary;
    private final String source;
    private final String geography;

    public EmissionFactor(String mode, String version, double valueKgCo2ePerKm,
                          String unit, String boundary, String source, String geography) {
        this.mode = Objects.requireNonNull(mode, "mode must not be null");
        this.version = Objects.requireNonNull(version, "version must not be null");
        this.valueKgCo2ePerKm = valueKgCo2ePerKm;
        this.unit = unit == null ? "kg_co2e_per_km" : unit;
        this.boundary = boundary == null ? "direct" : boundary;
        this.source = source == null ? "Documented factor" : source;
        this.geography = geography == null ? "MY" : geography;
    }

    public String getMode() {
        return mode;
    }

    public String getVersion() {
        return version;
    }

    public double getValueKgCo2ePerKm() {
        return valueKgCo2ePerKm;
    }

    public String getUnit() {
        return unit;
    }

    public String getBoundary() {
        return boundary;
    }

    public String getSource() {
        return source;
    }

    public String getGeography() {
        return geography;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EmissionFactor factor = (EmissionFactor) o;
        return Double.compare(factor.valueKgCo2ePerKm, valueKgCo2ePerKm) == 0 &&
                Objects.equals(mode, factor.mode) &&
                Objects.equals(version, factor.version) &&
                Objects.equals(unit, factor.unit) &&
                Objects.equals(boundary, factor.boundary) &&
                Objects.equals(source, factor.source) &&
                Objects.equals(geography, factor.geography);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mode, version, valueKgCo2ePerKm, unit, boundary, source, geography);
    }
}
