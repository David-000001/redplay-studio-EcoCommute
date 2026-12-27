package com.example.um_ecocommute.reporting;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/** Read-only presentation model. Suppressed values are never exposed to the UI. */
public final class MobilitySummary {
    public static final List<String> MODES = Collections.unmodifiableList(Arrays.asList(
            "walk", "bicycle", "bus", "train", "car", "motorcycle", "rideshare"));
    public final String mode;
    public final boolean suppressed;
    private final long tripCount;
    private final double distanceKm;
    private final double co2eKg;

    private MobilitySummary(String mode, boolean suppressed, long count, double km, double kg) {
        this.mode = mode;
        this.suppressed = suppressed;
        tripCount = count;
        distanceKm = km;
        co2eKg = kg;
    }

    public static MobilitySummary parse(String mode, Object suppressed,
                                        Object count, Object km, Object kg) {
        if (!MODES.contains(mode) || !(suppressed instanceof Boolean)) {
            throw new IllegalArgumentException("Invalid summary metadata");
        }
        if (Boolean.TRUE.equals(suppressed)) {
            return new MobilitySummary(mode, true, 0, 0, 0);
        }
        if (!(count instanceof Long) && !(count instanceof Integer)) {
            throw new IllegalArgumentException("Invalid trip count");
        }
        long trips = ((Number) count).longValue();
        if (trips < 0) throw new IllegalArgumentException("Negative trip count");
        // Also hide a malformed public group whose count is below the threshold.
        if (trips < 5) return new MobilitySummary(mode, true, 0, 0, 0);
        return new MobilitySummary(mode, false, trips, nonnegative(km), nonnegative(kg));
    }

    private static double nonnegative(Object raw) {
        if (!(raw instanceof Number)) throw new IllegalArgumentException("Missing numeric total");
        double number = ((Number) raw).doubleValue();
        if (Double.isNaN(number) || Double.isInfinite(number) || number < 0) {
            throw new IllegalArgumentException("Invalid numeric total");
        }
        return number;
    }

    private void requireVisible() {
        if (suppressed) throw new IllegalStateException("Suppressed totals must not be displayed");
    }
    public long tripCount() { requireVisible(); return tripCount; }
    public double distanceKm() { requireVisible(); return distanceKm; }
    public double co2eKg() { requireVisible(); return co2eKg; }

    public String label() {
        switch (mode) {
            case "walk": return "Walk";
            case "bicycle": return "Cycle";
            case "bus": return "Bus";
            case "train": return "Train";
            case "car": return "Car";
            case "motorcycle": return "Motorcycle";
            case "rideshare": return "Rideshare";
            default: throw new IllegalStateException("Unknown mode");
        }
    }

    /** PR #35 publishes Monday-based UTC weeks, including ISO year boundaries. */
    public static long utcWeekStart(long now) {
        Calendar week = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        week.setTimeInMillis(now);
        week.set(Calendar.HOUR_OF_DAY, 0);
        week.set(Calendar.MINUTE, 0);
        week.set(Calendar.SECOND, 0);
        week.set(Calendar.MILLISECOND, 0);
        int daysSinceMonday = (week.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        week.add(Calendar.DAY_OF_MONTH, -daysSinceMonday);
        return week.getTimeInMillis();
    }
}
