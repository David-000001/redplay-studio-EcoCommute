package com.example.um_ecocommute.reporting;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

public final class MobilitySummary {

    public enum Period {
        WEEK, MONTH, ALL
    }

    public static final long WEEK_MILLIS =
            7L * 24 * 60 * 60 * 1000;

    public static final List<String> MODES =
            Collections.unmodifiableList(Arrays.asList(
                    "walk", "bicycle", "bus", "train",
                    "car", "motorcycle", "rideshare"
            ));

    public final String mode;
    public final boolean suppressed;
    public final boolean hasOmittedGroups;

    private final long tripCount;
    private final double distanceKm;
    private final double co2eKg;

    private MobilitySummary(
            String mode,
            boolean suppressed,
            boolean omitted,
            long count,
            double km,
            double kg) {

        this.mode = mode;
        this.suppressed = suppressed;
        this.hasOmittedGroups = omitted;
        this.tripCount = count;
        this.distanceKm = km;
        this.co2eKg = kg;
    }

    public static MobilitySummary parse(
            String mode,
            Object suppressed,
            Object count,
            Object km,
            Object kg) {

        if (!MODES.contains(mode)
                || !(suppressed instanceof Boolean)) {
            throw new IllegalArgumentException(
                    "Invalid summary metadata");
        }

        if (Boolean.TRUE.equals(suppressed)) {
            return hidden(mode);
        }

        if (!(count instanceof Long)
                && !(count instanceof Integer)) {
            throw new IllegalArgumentException(
                    "Invalid trip count");
        }

        long trips = ((Number) count).longValue();

        if (trips < 0) {
            throw new IllegalArgumentException(
                    "Negative trip count");
        }

        if (trips < 5) {
            return hidden(mode);
        }

        return new MobilitySummary(
                mode,
                false,
                false,
                trips,
                nonnegative(km),
                nonnegative(kg)
        );
    }

    private static MobilitySummary hidden(String mode) {
        return new MobilitySummary(
                mode, true, true, 0, 0, 0);
    }

    private static double nonnegative(Object raw) {
        if (!(raw instanceof Number)) {
            throw new IllegalArgumentException(
                    "Missing numeric total");
        }

        double value = ((Number) raw).doubleValue();

        if (Double.isNaN(value)
                || Double.isInfinite(value)
                || value < 0) {
            throw new IllegalArgumentException(
                    "Invalid numeric total");
        }

        return value;
    }

    private void requireVisible() {
        if (suppressed) {
            throw new IllegalStateException(
                    "Suppressed totals must not be displayed");
        }
    }

    public long tripCount() {
        requireVisible();
        return tripCount;
    }

    public double distanceKm() {
        requireVisible();
        return distanceKm;
    }

    public double co2eKg() {
        requireVisible();
        return co2eKg;
    }

    public String label() {
        switch (mode) {
            case "walk":
                return "Walk";
            case "bicycle":
                return "Cycle";
            case "bus":
                return "Bus";
            case "train":
                return "Train";
            case "car":
                return "Car";
            case "motorcycle":
                return "Motorcycle";
            case "rideshare":
                return "Rideshare";
            default:
                throw new IllegalStateException("Unknown mode");
        }
    }

    public static Map<String, MobilitySummary> aggregate(
            Iterable<MobilitySummary> rows) {

        Map<String, MobilitySummary> totals =
                new LinkedHashMap<>();

        for (MobilitySummary row : rows) {
            MobilitySummary old = totals.get(row.mode);

            if (old == null) {
                totals.put(row.mode, row);
                continue;
            }

            boolean omitted =
                    old.hasOmittedGroups || row.hasOmittedGroups;

            if (old.suppressed && row.suppressed) {
                totals.put(row.mode, hidden(row.mode));
                continue;
            }

            long count = Math.addExact(
                    old.suppressed ? 0 : old.tripCount,
                    row.suppressed ? 0 : row.tripCount
            );

            double km = nonnegative(
                    (old.suppressed ? 0 : old.distanceKm)
                            + (row.suppressed ? 0 : row.distanceKm)
            );

            double kg = nonnegative(
                    (old.suppressed ? 0 : old.co2eKg)
                            + (row.suppressed ? 0 : row.co2eKg)
            );

            totals.put(
                    row.mode,
                    new MobilitySummary(
                            row.mode,
                            false,
                            omitted,
                            count,
                            km,
                            kg
                    )
            );
        }

        return totals;
    }

    public static long utcWeekStart(long now) {
        Calendar week =
                Calendar.getInstance(TimeZone.getTimeZone("UTC"));

        week.setTimeInMillis(now);
        week.set(Calendar.HOUR_OF_DAY, 0);
        week.set(Calendar.MINUTE, 0);
        week.set(Calendar.SECOND, 0);
        week.set(Calendar.MILLISECOND, 0);

        int daysSinceMonday =
                (week.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        week.add(Calendar.DAY_OF_MONTH, -daysSinceMonday);

        return week.getTimeInMillis();
    }

    // Start is inclusive; end is exclusive.
    // MONTH selects weeks whose UTC start date is in the month.
    public static long[] bounds(Period period, long now) {
        long weekStart = utcWeekStart(now);
        long end = Math.addExact(weekStart, WEEK_MILLIS);

        if (period == Period.WEEK) {
            return new long[]{weekStart, end};
        }

        if (period == Period.ALL) {
            return new long[]{Long.MIN_VALUE, end};
        }

        if (period != Period.MONTH) {
            throw new IllegalArgumentException("Invalid period");
        }

        Calendar month =
                Calendar.getInstance(TimeZone.getTimeZone("UTC"));

        month.setTimeInMillis(now);
        month.set(Calendar.DAY_OF_MONTH, 1);
        month.set(Calendar.HOUR_OF_DAY, 0);
        month.set(Calendar.MINUTE, 0);
        month.set(Calendar.SECOND, 0);
        month.set(Calendar.MILLISECOND, 0);

        long start = month.getTimeInMillis();
        month.add(Calendar.MONTH, 1);

        return new long[]{
                start,
                Math.min(month.getTimeInMillis(), end)
        };
    }

    public static void validateWeek(long start, long inclusiveEnd) {
        if (utcWeekStart(start) != start
                || inclusiveEnd
                != Math.addExact(start, WEEK_MILLIS - 1)) {

            throw new IllegalArgumentException(
                    "Invalid weekly summary period");
        }
    }
}