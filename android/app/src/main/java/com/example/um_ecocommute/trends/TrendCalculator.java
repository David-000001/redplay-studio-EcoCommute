package com.example.um_ecocommute.trends;

import com.example.um_ecocommute.emissions.EmissionFactors;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Core trend calculator for FR-09 / Issue #13.
 * Aggregates personal commute distance and emissions by week or by mode.
 * Recomputes exact totals whenever trips are created, edited, or deleted.
 */
public class TrendCalculator {

    private static final SimpleDateFormat WEEK_FORMAT =
            new SimpleDateFormat("dd MMM", Locale.ENGLISH);

    /**
     * Calculates personal commute summary and trend breakdowns from a list of trip records.
     * Recomputing from the current list guarantees edits and deletes update totals exactly once.
     *
     * @param trips list of user's personal journeys
     * @return TrendsSummary containing overall totals and weekly / mode trend breakdowns
     */
    public static TrendsSummary calculate(List<TripRecord> trips) {
        if (trips == null || trips.isEmpty()) {
            return new TrendsSummary(0, 0.0, 0.0, Collections.emptyList(), Collections.emptyList());
        }

        int totalTrips = trips.size();
        double totalDistanceKm = 0.0;
        double totalCo2eKg = 0.0;

        // Mode aggregation maps
        Map<String, ModeAccumulator> modeMap = new LinkedHashMap<>();
        for (String modeKey : EmissionFactors.getRegisteredModes()) {
            modeMap.put(modeKey, new ModeAccumulator(modeKey, EmissionFactors.getDisplayName(modeKey)));
        }

        // Weekly aggregation map (keyed by week start epoch millis for chronological sorting)
        Map<Long, WeekAccumulator> weekMap = new TreeMap<>();

        for (TripRecord trip : trips) {
            double km = trip.getDistanceKm();
            totalDistanceKm += km;

            Double co2e = trip.getCo2eKg();
            double co2eVal = (trip.isEstimated() && co2e != null) ? co2e : 0.0;
            totalCo2eKg += co2eVal;

            // Mode Accumulation
            String modeKey = trip.getMode();
            ModeAccumulator modeAcc = modeMap.get(modeKey);
            if (modeAcc == null) {
                String displayName = EmissionFactors.getDisplayName(modeKey);
                modeAcc = new ModeAccumulator(modeKey, displayName);
                modeMap.put(modeKey, modeAcc);
            }
            modeAcc.tripCount++;
            modeAcc.distanceKm += km;
            modeAcc.co2eKg += co2eVal;

            // Week Accumulation
            long weekStart = getStartOfWeek(trip.getTripDate());
            WeekAccumulator weekAcc = weekMap.get(weekStart);
            if (weekAcc == null) {
                weekAcc = new WeekAccumulator(weekStart);
                weekMap.put(weekStart, weekAcc);
            }
            weekAcc.tripCount++;
            weekAcc.distanceKm += km;
            weekAcc.co2eKg += co2eVal;
        }

        totalDistanceKm = round3(totalDistanceKm);
        totalCo2eKg = round3(totalCo2eKg);

        // Build Mode Trend Items
        List<TrendItem> modeItems = new ArrayList<>();
        for (ModeAccumulator acc : modeMap.values()) {
            if (acc.tripCount > 0) {
                double distPct = totalDistanceKm > 0 ? (acc.distanceKm / totalDistanceKm) * 100.0 : 0.0;
                double co2Pct = totalCo2eKg > 0 ? (acc.co2eKg / totalCo2eKg) * 100.0 : 0.0;
                modeItems.add(new TrendItem(
                        acc.displayName, acc.modeKey, acc.tripCount,
                        round3(acc.distanceKm), round3(acc.co2eKg),
                        round1(distPct), round1(co2Pct)
                ));
            }
        }

        // Build Weekly Trend Items
        List<TrendItem> weeklyItems = new ArrayList<>();
        for (WeekAccumulator acc : weekMap.values()) {
            double distPct = totalDistanceKm > 0 ? (acc.distanceKm / totalDistanceKm) * 100.0 : 0.0;
            double co2Pct = totalCo2eKg > 0 ? (acc.co2eKg / totalCo2eKg) * 100.0 : 0.0;
            weeklyItems.add(new TrendItem(
                    acc.getWeekLabel(), String.valueOf(acc.weekStartMillis), acc.tripCount,
                    round3(acc.distanceKm), round3(acc.co2eKg),
                    round1(distPct), round1(co2Pct)
            ));
        }

        return new TrendsSummary(totalTrips, totalDistanceKm, totalCo2eKg, weeklyItems, modeItems);
    }

    public static long getStartOfWeek(Date date) {
        Calendar c = Calendar.getInstance(Locale.ENGLISH);
        c.setTime(date);
        c.setFirstDayOfWeek(Calendar.MONDAY);
        c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static class ModeAccumulator {
        final String modeKey;
        final String displayName;
        int tripCount = 0;
        double distanceKm = 0.0;
        double co2eKg = 0.0;

        ModeAccumulator(String modeKey, String displayName) {
            this.modeKey = modeKey;
            this.displayName = displayName;
        }
    }

    private static class WeekAccumulator {
        final long weekStartMillis;
        int tripCount = 0;
        double distanceKm = 0.0;
        double co2eKg = 0.0;

        WeekAccumulator(long weekStartMillis) {
            this.weekStartMillis = weekStartMillis;
        }

        String getWeekLabel() {
            Date start = new Date(weekStartMillis);
            Date end = new Date(weekStartMillis + 6L * 24L * 3600L * 1000L);
            return WEEK_FORMAT.format(start) + " - " + WEEK_FORMAT.format(end);
        }
    }
}
