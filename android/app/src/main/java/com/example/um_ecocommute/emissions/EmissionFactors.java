package com.example.um_ecocommute.emissions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of documented emission factors for campus transport modes.
 * Cites documented factors with clear boundary, region and version scope.
 */
public class EmissionFactors {

    private static final Map<String, EmissionFactor> REGISTERED_FACTORS;

    static {
        Map<String, EmissionFactor> map = new LinkedHashMap<>();

        // Walk: Direct zero-emission active transport
        map.put("walk", new EmissionFactor(
                "walk", "walk-v1", 0.0,
                "kg_co2e_per_km", "direct",
                "IPCC Guidelines 2006, Vol 2 Ch 3, Active transport (zero direct)", "MY"
        ));

        // Bicycle: Direct zero-emission active transport
        map.put("bicycle", new EmissionFactor(
                "bicycle", "bicycle-v1", 0.0,
                "kg_co2e_per_km", "direct",
                "IPCC Guidelines 2006, Vol 2 Ch 3, Active transport (zero direct)", "MY"
        ));

        // Bus: Public / shuttle bus (average passenger-km factor)
        map.put("bus", new EmissionFactor(
                "bus", "bus-v1", 0.089,
                "kg_co2e_per_km", "direct",
                "UK DESNZ GHG Conversion Factors 2024, Business travel – bus, Local bus", "MY"
        ));

        // Train: Electric rail (KTM / MRT / LRT campus lines per passenger-km)
        map.put("train", new EmissionFactor(
                "train", "train-v1", 0.041,
                "kg_co2e_per_km", "direct",
                "UK DESNZ GHG Conversion Factors 2024, Business travel – land, National rail", "MY"
        ));

        // Car: Medium single-occupant petrol passenger vehicle
        map.put("car", new EmissionFactor(
                "car", "car-v1", 0.171,
                "kg_co2e_per_km", "direct",
                "UK DESNZ GHG Conversion Factors 2024, Business travel – land, Average car", "MY"
        ));

        // Motorcycle: Medium petrol motorcycle / scooter
        map.put("motorcycle", new EmissionFactor(
                "motorcycle", "motorcycle-v1", 0.103,
                "kg_co2e_per_km", "direct",
                "UK DESNZ GHG Conversion Factors 2024, Business travel – land, Motorbike", "MY"
        ));

        // Rideshare / Grab: Solo rider passenger car (1 occupant allocation = 0.171 kg CO2e/km)
        map.put("rideshare", new EmissionFactor(
                "rideshare", "rideshare-v1", 0.171,
                "kg_co2e_per_km", "direct",
                "UK DESNZ GHG Conversion Factors 2024, Business travel – land, Grab (1 pax)", "MY"
        ));

        REGISTERED_FACTORS = Collections.unmodifiableMap(map);
    }

    public static EmissionFactor getFactorForMode(String mode) {
        if (mode == null) return null;
        return REGISTERED_FACTORS.get(mode.toLowerCase().trim());
    }

    public static List<String> getRegisteredModes() {
        return new ArrayList<>(REGISTERED_FACTORS.keySet());
    }

    public static Map<String, EmissionFactor> getAllFactors() {
        return REGISTERED_FACTORS;
    }

    public static String getDisplayName(String mode) {
        if (mode == null) return "Unknown mode";
        switch (mode.toLowerCase().trim()) {
            case "walk": return "Walk";
            case "bicycle": return "Bicycle";
            case "bus": return "Public / Shuttle Bus";
            case "train": return "Train / Rail";
            case "rideshare": return "Grab / Rideshare";
            case "motorcycle": return "Motorcycle";
            case "car": return "Private Car";
            default: return mode.substring(0, 1).toUpperCase() + mode.substring(1);
        }
    }
}
