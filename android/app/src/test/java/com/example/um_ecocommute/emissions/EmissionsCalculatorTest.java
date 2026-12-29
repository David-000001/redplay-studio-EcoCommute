package com.example.um_ecocommute.emissions;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class EmissionsCalculatorTest {

    @Test
    public void estimateKgCo2eFromDistanceAndModeFactor() {
        // Bus: 10.0 km * 0.089 kg CO2e/km = 0.890 kg CO2e
        EmissionResult busResult = EmissionsCalculator.calculate("bus", 10.0);
        assertTrue(busResult.isEstimated());
        assertEquals("estimated", busResult.getEstimateStatus());
        assertEquals(0.890, busResult.getCo2eKg(), 0.0001);
        assertEquals("bus-v1", busResult.getFactorVersion());
        assertEquals("UK DESNZ GHG Conversion Factors 2024, Business travel – bus, Local bus", busResult.getFactorSource());

        // Car: 10.0 km * 0.171 kg CO2e/km = 1.710 kg CO2e
        EmissionResult carResult = EmissionsCalculator.calculate("car", 10.0);
        assertTrue(carResult.isEstimated());
        assertEquals(1.710, carResult.getCo2eKg(), 0.0001);
        assertEquals("car-v1", carResult.getFactorVersion());
        assertEquals("UK DESNZ GHG Conversion Factors 2024, Business travel – land, Average car", carResult.getFactorSource());

        // Train: 10.0 km * 0.041 kg CO2e/km = 0.410 kg CO2e
        EmissionResult trainResult = EmissionsCalculator.calculate("train", 10.0);
        assertTrue(trainResult.isEstimated());
        assertEquals(0.410, trainResult.getCo2eKg(), 0.0001);
        assertEquals("train-v1", trainResult.getFactorVersion());

        // Motorcycle: 10.0 km * 0.113 kg CO2e/km = 1.130 kg CO2e
        EmissionResult motorcycleResult = EmissionsCalculator.calculate("motorcycle", 10.0);
        assertTrue(motorcycleResult.isEstimated());
        assertEquals(1.130, motorcycleResult.getCo2eKg(), 0.0001);

        // Rideshare (Grab solo rider = 1 occupant car allocation = 0.171 kg CO2e/km): 10.0 km * 0.171 = 1.710 kg CO2e
        EmissionResult rideshareResult = EmissionsCalculator.calculate("rideshare", 10.0);
        assertTrue(rideshareResult.isEstimated());
        assertEquals(1.710, rideshareResult.getCo2eKg(), 0.0001);
        assertEquals("rideshare-v1", rideshareResult.getFactorVersion());
        assertEquals("UK DESNZ GHG Conversion Factors 2024, Business travel – land, Grab (1 pax)", rideshareResult.getFactorSource());
    }

    @Test
    public void decimalPrecisionRounding() {
        // 7.333 km * 0.089 = 0.652637 -> rounded to 3 decimal places = 0.653
        EmissionResult result = EmissionsCalculator.calculate("bus", 7.333);
        assertTrue(result.isEstimated());
        assertEquals(0.653, result.getCo2eKg(), 0.0001);
    }

    @Test
    public void caseInsensitiveAndTrimmedModeInput() {
        EmissionResult r1 = EmissionsCalculator.calculate("BUS", 5.0);
        assertTrue(r1.isEstimated());
        assertEquals("bus-v1", r1.getFactorVersion());

        EmissionResult r2 = EmissionsCalculator.calculate("  bus  ", 5.0);
        assertTrue(r2.isEstimated());
        assertEquals("bus-v1", r2.getFactorVersion());
    }

    @Test
    public void nullAndEmptyModeHandling() {
        EmissionResult nullMode = EmissionsCalculator.calculate(null, 5.0);
        assertFalse(nullMode.isEstimated());
        assertEquals("unavailable", nullMode.getEstimateStatus());

        EmissionResult emptyMode = EmissionsCalculator.calculate("", 5.0);
        assertFalse(emptyMode.isEstimated());
        assertEquals("unavailable", emptyMode.getEstimateStatus());
    }

    @Test
    public void zeroEmissionsForWalkAndBicycle() {
        // Walk: zero direct emissions
        EmissionResult walkResult = EmissionsCalculator.calculate("walk", 10.0);
        assertTrue(walkResult.isEstimated());
        assertTrue(walkResult.isZeroEmission());
        assertEquals(0.0, walkResult.getCo2eKg(), 0.0001);
        assertEquals("walk-v1", walkResult.getFactorVersion());
        assertEquals("IPCC 2006 Vol 2 Ch 3 (Zero direct emissions)", walkResult.getFactorSource());

        // Bicycle: zero direct emissions
        EmissionResult cycleResult = EmissionsCalculator.calculate("bicycle", 10.0);
        assertTrue(cycleResult.isEstimated());
        assertTrue(cycleResult.isZeroEmission());
        assertEquals(0.0, cycleResult.getCo2eKg(), 0.0001);
        assertEquals("bicycle-v1", cycleResult.getFactorVersion());
    }

    @Test
    public void unavailableFactorStatus() {
        // Unknown mode should produce estimateStatus = "unavailable" and null co2eKg
        EmissionResult result = EmissionsCalculator.calculate("hoverboard", 10.0);
        assertFalse(result.isEstimated());
        assertEquals("unavailable", result.getEstimateStatus());
        assertNull(result.getCo2eKg());
        assertEquals("unavailable", result.getFactorVersion());
        assertEquals("No factor registered", result.getFactorSource());
        assertEquals("Unavailable", result.getFormattedCo2e());
    }

    @Test
    public void compareModesAtSameDistance() {
        double distanceKm = 10.0;
        List<ModeComparisonItem> items = EmissionsCalculator.compareModes(distanceKm);

        assertNotNull(items);
        assertFalse(items.isEmpty());

        ModeComparisonItem carItem = null;
        ModeComparisonItem trainItem = null;
        ModeComparisonItem busItem = null;
        ModeComparisonItem rideshareItem = null;

        for (ModeComparisonItem item : items) {
            if ("car".equals(item.getMode())) carItem = item;
            if ("train".equals(item.getMode())) trainItem = item;
            if ("bus".equals(item.getMode())) busItem = item;
            if ("rideshare".equals(item.getMode())) rideshareItem = item;
        }

        assertNotNull(carItem);
        assertNotNull(trainItem);
        assertNotNull(busItem);
        assertNotNull(rideshareItem);

        // Car is baseline
        assertTrue(carItem.isBaseline());
        assertEquals(1.710, carItem.getResult().getCo2eKg(), 0.0001);

        // Train comparison: 1.710 car vs 0.410 train -> 1.300 kg less than car (estimate)
        assertEquals(1.300, trainItem.getCo2eSavedKg(), 0.001);
        assertEquals(76.0, trainItem.getPercentSavings(), 0.1);
        assertTrue(trainItem.getComparisonSummary().contains("less than car (estimate"));

        // Bus comparison: 1.710 car vs 0.890 bus -> 0.820 kg less than car (estimate)
        assertEquals(0.820, busItem.getCo2eSavedKg(), 0.001);
        assertEquals(48.0, busItem.getPercentSavings(), 0.1);

        // Rideshare (Grab solo rider) = 1.710 kg -> equal emissions
        assertEquals(0.000, rideshareItem.getCo2eSavedKg(), 0.001);
        assertEquals(0.0, rideshareItem.getPercentSavings(), 0.1);
    }

    @Test
    public void labelsFactorScopeVersionAndCitation() {
        EmissionResult busResult = EmissionsCalculator.calculate("bus", 5.0);
        String label = busResult.getMetadataLabel();

        assertTrue(label.contains("Scope: direct"));
        assertTrue(label.contains("Version: bus-v1"));
        assertTrue(label.contains("Source: UK DESNZ GHG Conversion Factors 2024, Business travel – bus, Local bus"));
        assertEquals("direct", busResult.getBoundary());
        assertEquals("MY", busResult.getGeography());
    }

    @Test
    public void validationRejectsInvalidDistance() {
        // Zero distance
        EmissionResult zero = EmissionsCalculator.calculate("bus", 0.0);
        assertFalse(zero.isEstimated());
        assertNull(zero.getCo2eKg());

        // Negative distance
        EmissionResult negative = EmissionsCalculator.calculate("bus", -5.0);
        assertFalse(negative.isEstimated());
        assertNull(negative.getCo2eKg());

        // Maximum allowed boundary distance (1000.0 km) is valid
        EmissionResult maxValid = EmissionsCalculator.calculate("bus", 1000.0);
        assertTrue(maxValid.isEstimated());
        assertEquals(89.0, maxValid.getCo2eKg(), 0.0001);

        // Distance over limit (> 1000)
        EmissionResult overLimit = EmissionsCalculator.calculate("bus", 1001.0);
        assertFalse(overLimit.isEstimated());
        assertNull(overLimit.getCo2eKg());

        // NaN
        EmissionResult nan = EmissionsCalculator.calculate("bus", Double.NaN);
        assertFalse(nan.isEstimated());
        assertNull(nan.getCo2eKg());
    }
}
