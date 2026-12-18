package com.example.um_ecocommute.emissions;

import com.example.um_ecocommute.journeys.JourneyValidation;

import java.util.ArrayList;
import java.util.List;

/**
 * Calculates commute greenhouse gas emissions (kg CO2e) and mode comparisons.
 * Enforces climate methodology requirements (FR-08 / Issue #12):
 * - Estimate = distance (km) * documented mode factor (kg CO2e / km)
 * - Walk & cycle return zero emissions with 'estimated' status
 * - Unavailable factor produces 'unavailable' status with no numeric value
 * - Same-distance mode comparison with factor scope, version and citation labeling
 */
public class EmissionsCalculator {

    public static final String METHODOLOGY_NOTE =
            "Factor boundary: Direct operating emissions (kg CO₂e/passenger-km). " +
            "Same-distance mode comparisons show illustrative scenario differences, not measured carbon offsets.";

    /**
     * Estimates emissions for a given mode and distance.
     *
     * @param mode transport mode key (e.g., "walk", "bus", "car")
     * @param distanceKm positive distance in kilometres (0 < distance <= 1000)
     * @return EmissionResult containing calculated kg CO2e or unavailable status
     */
    public static EmissionResult calculate(String mode, double distanceKm) {
        if (!isValidDistance(distanceKm)) {
            return EmissionResult.unavailable(mode, distanceKm);
        }

        EmissionFactor factor = EmissionFactors.getFactorForMode(mode);
        if (factor == null) {
            return EmissionResult.unavailable(mode, distanceKm);
        }

        // Calculate co2e: distance * factor rate, rounded to 3 decimal places
        double rawCo2e = distanceKm * factor.getValueKgCo2ePerKm();
        double roundedCo2e = Math.round(rawCo2e * 1000.0) / 1000.0;

        return new EmissionResult(
                factor.getMode(),
                distanceKm,
                EmissionResult.STATUS_ESTIMATED,
                roundedCo2e,
                factor.getVersion(),
                factor.getSource(),
                factor.getBoundary(),
                factor.getGeography(),
                factor.getUnit(),
                factor.getValueKgCo2ePerKm()
        );
    }

    /**
     * Compares all registered transport modes for a given distance.
     *
     * @param distanceKm distance in kilometres for comparison
     * @return List of ModeComparisonItem containing relative emissions and savings vs car
     */
    public static List<ModeComparisonItem> compareModes(double distanceKm) {
        List<ModeComparisonItem> items = new ArrayList<>();
        if (!isValidDistance(distanceKm)) {
            return items;
        }

        // Baseline: Private car
        EmissionResult carResult = calculate("car", distanceKm);
        Double carCo2e = carResult.isEstimated() ? carResult.getCo2eKg() : null;

        List<String> modes = EmissionFactors.getRegisteredModes();
        for (String mode : modes) {
            EmissionResult result = calculate(mode, distanceKm);
            boolean isBaseline = "car".equalsIgnoreCase(mode);
            String displayName = EmissionFactors.getDisplayName(mode);

            Double co2eSavedKg = null;
            Double percentSavings = null;

            if (carCo2e != null && result.isEstimated() && result.getCo2eKg() != null) {
                double diff = carCo2e - result.getCo2eKg();
                co2eSavedKg = Math.round(diff * 1000.0) / 1000.0;

                if (carCo2e > 0) {
                    double percent = (diff / carCo2e) * 100.0;
                    percentSavings = Math.round(percent * 10.0) / 10.0;
                } else {
                    percentSavings = 0.0;
                }
            }

            items.add(new ModeComparisonItem(
                    mode, displayName, distanceKm, result, carCo2e,
                    co2eSavedKg, percentSavings, isBaseline
            ));
        }

        return items;
    }

    private static boolean isValidDistance(double distanceKm) {
        return !Double.isNaN(distanceKm) &&
                !Double.isInfinite(distanceKm) &&
                distanceKm > 0.0 &&
                distanceKm <= 1000.0;
    }
}
