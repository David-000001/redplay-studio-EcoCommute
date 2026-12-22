package com.example.um_ecocommute.trends;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Summary data container holding overall personal commute statistics and grouped trends.
 */
public class TrendsSummary {
    private final int totalTrips;
    private final double totalDistanceKm;
    private final double totalCo2eKg;
    private final List<TrendItem> weeklyTrends;
    private final List<TrendItem> modeTrends;

    public TrendsSummary(int totalTrips, double totalDistanceKm, double totalCo2eKg,
                         List<TrendItem> weeklyTrends, List<TrendItem> modeTrends) {
        this.totalTrips = Math.max(0, totalTrips);
        this.totalDistanceKm = Math.max(0.0, totalDistanceKm);
        this.totalCo2eKg = Math.max(0.0, totalCo2eKg);
        this.weeklyTrends = weeklyTrends == null ? Collections.emptyList() : Collections.unmodifiableList(weeklyTrends);
        this.modeTrends = modeTrends == null ? Collections.emptyList() : Collections.unmodifiableList(modeTrends);
    }

    public int getTotalTrips() {
        return totalTrips;
    }

    public double getTotalDistanceKm() {
        return totalDistanceKm;
    }

    public double getTotalCo2eKg() {
        return totalCo2eKg;
    }

    public List<TrendItem> getWeeklyTrends() {
        return weeklyTrends;
    }

    public List<TrendItem> getModeTrends() {
        return modeTrends;
    }

    public String getFormattedTotalDistance() {
        return String.format(Locale.ENGLISH, "%.2f km", totalDistanceKm);
    }

    public String getFormattedTotalCo2e() {
        return String.format(Locale.ENGLISH, "%.3f kg CO₂e", totalCo2eKg);
    }

    public String getFormattedAvgIntensity() {
        if (totalDistanceKm <= 0) {
            return "0.000 kg/km";
        }
        double avg = totalCo2eKg / totalDistanceKm;
        return String.format(Locale.ENGLISH, "%.3f kg/km", avg);
    }

    public boolean isEmpty() {
        return totalTrips == 0;
    }
}
