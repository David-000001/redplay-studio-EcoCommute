package com.example.um_ecocommute.journeys;

/** Distance invariant shared with the #7 Firestore contract. */
public final class JourneyValidation {
    private JourneyValidation() {}
    public static double distance(String input) {
        double value;
        try { value = Double.parseDouble(input.trim()); }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a distance in kilometres.");
        }
        if (Double.isNaN(value) || Double.isInfinite(value) || value <= 0 || value > 1000) {
            throw new IllegalArgumentException("Distance must be greater than 0 and at most 1000 km.");
        }
        return value;
    }
}
