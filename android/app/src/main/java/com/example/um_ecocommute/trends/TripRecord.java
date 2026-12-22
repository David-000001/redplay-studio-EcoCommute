package com.example.um_ecocommute.trends;

import java.util.Date;
import java.util.Objects;

/**
 * Data model for a single commute trip used in personal trend aggregation.
 */
public class TripRecord {
    private final String tripId;
    private final Date tripDate;
    private final String mode;
    private final double distanceKm;
    private final String estimateStatus;
    private final Double co2eKg;

    public TripRecord(String tripId, Date tripDate, String mode, double distanceKm,
                      String estimateStatus, Double co2eKg) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.tripDate = Objects.requireNonNull(tripDate, "tripDate must not be null");
        this.mode = mode == null ? "" : mode.toLowerCase().trim();
        this.distanceKm = Math.max(0.0, distanceKm);
        this.estimateStatus = estimateStatus == null ? "unavailable" : estimateStatus;
        this.co2eKg = "estimated".equals(this.estimateStatus) ? co2eKg : null;
    }

    public String getTripId() {
        return tripId;
    }

    public Date getTripDate() {
        return tripDate;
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

    public boolean isEstimated() {
        return "estimated".equals(estimateStatus) && co2eKg != null;
    }
}
