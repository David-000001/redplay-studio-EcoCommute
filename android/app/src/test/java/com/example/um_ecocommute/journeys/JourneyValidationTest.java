package com.example.um_ecocommute.journeys;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class JourneyValidationTest {

    @Test
    public void acceptsValidDistances() {
        assertEquals(2.0, JourneyValidation.distance("2"), 0.000001);
        assertEquals(0.1, JourneyValidation.distance("0.1"), 0.000001);
        assertEquals(1000.0, JourneyValidation.distance("1000"), 0.000001);
    }

    @Test
    public void rejectsZero() {
        assertThrows(IllegalArgumentException.class,
                () -> JourneyValidation.distance("0"));
    }

    @Test
    public void rejectsNegativeDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> JourneyValidation.distance("-1"));
    }

    @Test
    public void rejectsDistanceOverLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> JourneyValidation.distance("1001"));
    }

    @Test
    public void rejectsLetters() {
        assertThrows(IllegalArgumentException.class,
                () -> JourneyValidation.distance("abc"));
    }

    @Test
    public void rejectsEmptyInput() {
        assertThrows(IllegalArgumentException.class,
                () -> JourneyValidation.distance(""));
    }

    @Test
    public void rejectsNonFiniteDistances() {
        assertThrows(IllegalArgumentException.class,
                () -> JourneyValidation.distance("NaN"));
        assertThrows(IllegalArgumentException.class,
                () -> JourneyValidation.distance("Infinity"));
    }
}