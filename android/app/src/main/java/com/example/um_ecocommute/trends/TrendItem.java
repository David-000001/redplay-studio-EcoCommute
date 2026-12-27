package com.example.um_ecocommute.trends;

import java.util.Locale;
import java.util.Objects;

/**
 * Represents a single aggregated trend bucket (grouped by week or by transport mode).
 */
public class TrendItem {
    private final String label;
    private final String key; // mode key or week start timestamp string
    private final int tripCount;
    private final double distanceKm;
    private final double co2eKg;
    private final double distancePercentage;
    private final double emissionsPercentage;

    public TrendItem(String label, String key, int tripCount, double distanceKm,
                     double co2eKg, double distancePercentage, double emissionsPercentage) {
        this.label = label == null ? "" : label;
        this.key = key == null ? "" : key;
        this.tripCount = Math.max(0, tripCount);
        this.distanceKm = Math.max(0.0, distanceKm);
        this.co2eKg = Math.max(0.0, co2eKg);
        this.distancePercentage = Math.max(0.0, Math.min(100.0, distancePercentage));
        this.emissionsPercentage = Math.max(0.0, Math.min(100.0, emissionsPercentage));
    }

    public String getLabel() {
        return label;
    }

    public String getKey() {
        return key;
    }

    public int getTripCount() {
        return tripCount;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public double getCo2eKg() {
        return co2eKg;
    }

    public double getDistancePercentage() {
        return distancePercentage;
    }

    public double getEmissionsPercentage() {
        return emissionsPercentage;
    }

    public String getFormattedDistance() {
        return String.format(Locale.ENGLISH, "%.2f km", distanceKm);
    }

    public String getFormattedCo2e() {
        return String.format(Locale.ENGLISH, "%.3f kg CO₂e", co2eKg);
    }

    public String getSummaryText() {
        return String.format(Locale.ENGLISH, "%d trip(s) · %.2f km (%.1f%%) · %.3f kg CO₂e",
                tripCount, distanceKm, distancePercentage, co2eKg);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TrendItem trendItem = (TrendItem) o;
        return tripCount == trendItem.tripCount &&
                Double.compare(trendItem.distanceKm, distanceKm) == 0 &&
                Double.compare(trendItem.co2eKg, co2eKg) == 0 &&
                Objects.equals(label, trendItem.label) &&
                Objects.equals(key, trendItem.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(label, key, tripCount, distanceKm, co2eKg);
    }
}
