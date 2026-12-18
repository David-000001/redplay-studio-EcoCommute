package com.example.um_ecocommute.emissions;

import java.util.Locale;
import java.util.Objects;

/**
 * Result of calculating greenhouse gas emissions (kg CO2e) for a transport mode and distance.
 * Implements acceptance criteria for estimating emissions and labeling factor metadata.
 */
public class EmissionResult {
    public static final String STATUS_ESTIMATED = "estimated";
    public static final String STATUS_UNAVAILABLE = "unavailable";

    private final String mode;
    private final double distanceKm;
    private final String estimateStatus;
    private final Double co2eKg; // Null if estimateStatus is unavailable
    private final String factorVersion;
    private final String factorSource;
    private final String boundary;
    private final String geography;
    private final String unit;
    private final Double valueKgCo2ePerKm;

    public EmissionResult(String mode, double distanceKm, String estimateStatus, Double co2eKg,
                          String factorVersion, String factorSource, String boundary,
                          String geography, String unit, Double valueKgCo2ePerKm) {
        this.mode = mode == null ? "" : mode;
        this.distanceKm = distanceKm;
        this.estimateStatus = estimateStatus == null ? STATUS_UNAVAILABLE : estimateStatus;
        this.co2eKg = STATUS_ESTIMATED.equals(this.estimateStatus) ? co2eKg : null;
        this.factorVersion = factorVersion == null ? "unavailable" : factorVersion;
        this.factorSource = factorSource == null ? "No factor registered" : factorSource;
        this.boundary = boundary == null ? "direct" : boundary;
        this.geography = geography == null ? "MY" : geography;
        this.unit = unit == null ? "kg_co2e_per_km" : unit;
        this.valueKgCo2ePerKm = valueKgCo2ePerKm;
    }

    public static EmissionResult unavailable(String mode, double distanceKm) {
        return new EmissionResult(
                mode, distanceKm, STATUS_UNAVAILABLE, null,
                "unavailable", "No factor registered", "direct",
                "MY", "kg_co2e_per_km", null
        );
    }

    public boolean isEstimated() {
        return STATUS_ESTIMATED.equals(estimateStatus);
    }

    public boolean isZeroEmission() {
        return isEstimated() && co2eKg != null && Math.abs(co2eKg) < 0.000001;
    }

    public String getMode() {
        return mode;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public String getEstimateStatus() {
        return estimateStatus;
    }

    public Double getCo2eKg() {
        return co2eKg;
    }

    public String getFactorVersion() {
        return factorVersion;
    }

    public String getFactorSource() {
        return factorSource;
    }

    public String getBoundary() {
        return boundary;
    }

    public String getGeography() {
        return geography;
    }

    public String getUnit() {
        return unit;
    }

    public Double getValueKgCo2ePerKm() {
        return valueKgCo2ePerKm;
    }

    public String getFormattedCo2e() {
        if (!isEstimated() || co2eKg == null) {
            return "Unavailable";
        }
        return String.format(Locale.ENGLISH, "%.3f kg CO₂e", co2eKg);
    }

    public String getMetadataLabel() {
        if (!isEstimated()) {
            return "Scope: " + boundary + " · Version: unavailable · Citation: " + factorSource;
        }
        return String.format(Locale.ENGLISH, "Scope: %s · Version: %s · Rate: %.3f kg/km · Source: %s",
                boundary, factorVersion, valueKgCo2ePerKm != null ? valueKgCo2ePerKm : 0.0, factorSource);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EmissionResult that = (EmissionResult) o;
        return Double.compare(that.distanceKm, distanceKm) == 0 &&
                Objects.equals(mode, that.mode) &&
                Objects.equals(estimateStatus, that.estimateStatus) &&
                Objects.equals(co2eKg, that.co2eKg) &&
                Objects.equals(factorVersion, that.factorVersion) &&
                Objects.equals(factorSource, that.factorSource);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mode, distanceKm, estimateStatus, co2eKg, factorVersion, factorSource);
    }
}
