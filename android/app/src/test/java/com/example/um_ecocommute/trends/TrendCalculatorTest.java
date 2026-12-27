package com.example.um_ecocommute.trends;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class TrendCalculatorTest {

    private static final long DAY_MS = 24L * 3600L * 1000L;

    @Test
    public void calculatesSummaryDistanceAndEmissions() {
        Date now = new Date();
        List<TripRecord> trips = new ArrayList<>();

        // Trip 1: Walk 2.0 km (0.000 kg CO2e)
        trips.add(new TripRecord("t1", now, "walk", 2.0, "estimated", 0.000));
        // Trip 2: Bus 10.0 km (0.890 kg CO2e)
        trips.add(new TripRecord("t2", now, "bus", 10.0, "estimated", 0.890));
        // Trip 3: Car 10.0 km (1.710 kg CO2e)
        trips.add(new TripRecord("t3", now, "car", 10.0, "estimated", 1.710));

        TrendsSummary summary = TrendCalculator.calculate(trips);

        assertNotNull(summary);
        assertFalse(summary.isEmpty());
        assertEquals(3, summary.getTotalTrips());
        assertEquals(22.00, summary.getTotalDistanceKm(), 0.001);
        assertEquals(2.600, summary.getTotalCo2eKg(), 0.001);
        assertEquals("22.00 km", summary.getFormattedTotalDistance());
        assertEquals("2.600 kg CO₂e", summary.getFormattedTotalCo2e());
    }

    @Test
    public void groupsByTransportMode() {
        Date now = new Date();
        List<TripRecord> trips = new ArrayList<>();

        trips.add(new TripRecord("t1", now, "bus", 15.0, "estimated", 1.335));
        trips.add(new TripRecord("t2", now, "bus", 5.0, "estimated", 0.445));
        trips.add(new TripRecord("t3", now, "car", 20.0, "estimated", 3.420));

        TrendsSummary summary = TrendCalculator.calculate(trips);
        List<TrendItem> modeTrends = summary.getModeTrends();

        assertNotNull(modeTrends);
        assertEquals(2, modeTrends.size());

        TrendItem busTrend = null;
        TrendItem carTrend = null;
        for (TrendItem item : modeTrends) {
            if ("bus".equals(item.getKey())) busTrend = item;
            if ("car".equals(item.getKey())) carTrend = item;
        }

        assertNotNull(busTrend);
        assertNotNull(carTrend);

        assertEquals(2, busTrend.getTripCount());
        assertEquals(20.00, busTrend.getDistanceKm(), 0.001);
        assertEquals(1.780, busTrend.getCo2eKg(), 0.001);
        assertEquals(50.0, busTrend.getDistancePercentage(), 0.1);

        assertEquals(1, carTrend.getTripCount());
        assertEquals(20.00, carTrend.getDistanceKm(), 0.001);
        assertEquals(3.420, carTrend.getCo2eKg(), 0.001);
        assertEquals(50.0, carTrend.getDistancePercentage(), 0.1);
    }

    @Test
    public void groupsByWeeklyPeriod() {
        // Date in Week 1
        Date dateW1 = new Date(1766000000000L); // ~Dec 2025
        // Date in Week 2 (10 days later)
        Date dateW2 = new Date(1766000000000L + 10L * DAY_MS);

        List<TripRecord> trips = new ArrayList<>();
        trips.add(new TripRecord("t1", dateW1, "bus", 10.0, "estimated", 0.890));
        trips.add(new TripRecord("t2", dateW2, "train", 10.0, "estimated", 0.410));

        TrendsSummary summary = TrendCalculator.calculate(trips);
        List<TrendItem> weeklyTrends = summary.getWeeklyTrends();

        assertNotNull(weeklyTrends);
        assertEquals(2, weeklyTrends.size());
        assertEquals(10.0, weeklyTrends.get(0).getDistanceKm(), 0.001);
        assertEquals(10.0, weeklyTrends.get(1).getDistanceKm(), 0.001);
    }

    @Test
    public void editsAndUpdateTotalsExactlyOnce() {
        Date now = new Date();
        List<TripRecord> trips = new ArrayList<>();

        trips.add(new TripRecord("t1", now, "walk", 2.0, "estimated", 0.000));
        trips.add(new TripRecord("t2", now, "bus", 10.0, "estimated", 0.890));
        trips.add(new TripRecord("t3", now, "car", 10.0, "estimated", 1.710));

        TrendsSummary initialSummary = TrendCalculator.calculate(trips);
        assertEquals(22.00, initialSummary.getTotalDistanceKm(), 0.001);
        assertEquals(2.600, initialSummary.getTotalCo2eKg(), 0.001);

        // EDIT Trip 2: change Bus distance from 10.0 km to 20.0 km (co2e = 1.780 kg)
        trips.set(1, new TripRecord("t2", now, "bus", 20.0, "estimated", 1.780));

        // Recompute trend summary
        TrendsSummary editedSummary = TrendCalculator.calculate(trips);
        assertEquals(3, editedSummary.getTotalTrips());
        assertEquals(32.00, editedSummary.getTotalDistanceKm(), 0.001);
        assertEquals(3.490, editedSummary.getTotalCo2eKg(), 0.001);
    }

    @Test
    public void deletesAndUpdateTotalsExactlyOnce() {
        Date now = new Date();
        List<TripRecord> trips = new ArrayList<>();

        trips.add(new TripRecord("t1", now, "walk", 2.0, "estimated", 0.000));
        trips.add(new TripRecord("t2", now, "bus", 10.0, "estimated", 0.890));
        trips.add(new TripRecord("t3", now, "car", 10.0, "estimated", 1.710));

        TrendsSummary initialSummary = TrendCalculator.calculate(trips);
        assertEquals(22.00, initialSummary.getTotalDistanceKm(), 0.001);

        // DELETE Trip 3 (Car 10 km, 1.710 kg)
        trips.remove(2);

        // Recompute trend summary
        TrendsSummary deletedSummary = TrendCalculator.calculate(trips);
        assertEquals(2, deletedSummary.getTotalTrips());
        assertEquals(12.00, deletedSummary.getTotalDistanceKm(), 0.001);
        assertEquals(0.890, deletedSummary.getTotalCo2eKg(), 0.001);
    }

    @Test
    public void handlesUnavailableEstimates() {
        Date now = new Date();
        List<TripRecord> trips = new ArrayList<>();

        trips.add(new TripRecord("t1", now, "bus", 10.0, "estimated", 0.890));
        // Trip with unavailable estimate (no numeric co2e)
        trips.add(new TripRecord("t2", now, "custom", 5.0, "unavailable", null));

        TrendsSummary summary = TrendCalculator.calculate(trips);

        assertEquals(2, summary.getTotalTrips());
        assertEquals(15.00, summary.getTotalDistanceKm(), 0.001); // Distance includes 5 km
        assertEquals(0.890, summary.getTotalCo2eKg(), 0.001);     // Emissions only counts estimated
    }
}
