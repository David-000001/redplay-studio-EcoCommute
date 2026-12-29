package com.example.um_ecocommute.emissions;

import java.util.Locale;

/**
 * Detailed comparison item representing one transport mode's performance at a set distance
 * relative to a baseline mode (e.g. single-occupant private car).
 */
public class ModeComparisonItem {
    private final String mode;
    private final String displayName;
    private final double distanceKm;
    private final EmissionResult result;
    private final Double baselineCo2eKg;
    private final Double co2eSavedKg;
    private final Double percentSavings;
    private final boolean isBaseline;

    public ModeComparisonItem(String mode, String displayName, double distanceKm,
                              EmissionResult result, Double baselineCo2eKg,
                              Double co2eSavedKg, Double percentSavings, boolean isBaseline) {
        this.mode = mode;
        this.displayName = displayName;
        this.distanceKm = distanceKm;
        this.result = result;
        this.baselineCo2eKg = baselineCo2eKg;
        this.co2eSavedKg = co2eSavedKg;
        this.percentSavings = percentSavings;
        this.isBaseline = isBaseline;
    }

    public String getMode() {
        return mode;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public EmissionResult getResult() {
        return result;
    }

    public Double getBaselineCo2eKg() {
        return baselineCo2eKg;
    }

    public Double getCo2eSavedKg() {
        return co2eSavedKg;
    }

    public Double getPercentSavings() {
        return percentSavings;
    }

    public boolean isBaseline() {
        return isBaseline;
    }

    public boolean isEstimated() {
        return result != null && result.isEstimated();
    }

    public String getFormattedCo2e() {
        return result != null ? result.getFormattedCo2e() : "Unavailable";
    }

    public String getComparisonSummary() {
        if (isBaseline) {
            return "Baseline car mode (highest direct emissions)";
        }
        if (!isEstimated()) {
            return "Estimate status: Unavailable (No factor registered)";
        }
        if (co2eSavedKg == null || percentSavings == null) {
            return "Comparison unavailable";
        }
        if (co2eSavedKg > 0) {
            return String.format(Locale.ENGLISH, "%.3f kg CO₂e less than car (estimate, %.1f%% lower)",
                    co2eSavedKg, percentSavings);
        } else if (co2eSavedKg < 0) {
            return String.format(Locale.ENGLISH, "%.3f kg CO₂e more than car (estimate, %.1f%% higher)",
                    Math.abs(co2eSavedKg), Math.abs(percentSavings));
        } else {
            return "Equal emissions to car baseline (estimate)";
        }
    }
}
