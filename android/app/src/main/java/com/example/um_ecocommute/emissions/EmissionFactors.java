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
                "MY GHG Inventory / IPCC 2006", "MY"
        ));

        // Bicycle: Direct zero-emission active transport
        map.put("bicycle", new EmissionFactor(
                "bicycle", "bicycle-v1", 0.0,
                "kg_co2e_per_km", "direct",
                "MY GHG Inventory / IPCC 2006", "MY"
        ));

        // Bus: Public / shuttle bus (average passenger-km factor)
        map.put("bus", new EmissionFactor(
                "bus", "bus-v1", 0.089,
                "kg_co2e_per_km", "direct",
                "MY GHG Inventory 2024", "MY"
        ));

        // Train: Electric rail (KTM / MRT / LRT campus lines per passenger-km)
        map.put("train", new EmissionFactor(
                "train", "train-v1", 0.041,
                "kg_co2e_per_km", "direct",
                "MY Energy Statistics 2024", "MY"
        ));

        // Car: Medium single-occupant petrol passenger vehicle
        map.put("car", new EmissionFactor(
                "car", "car-v1", 0.171,
                "kg_co2e_per_km", "direct",
                "MY Transport Sector Factor 2024", "MY"
        ));

        // Motorcycle: Medium petrol motorcycle / scooter
        map.put("motorcycle", new EmissionFactor(
                "motorcycle", "motorcycle-v1", 0.103,
                "kg_co2e_per_km", "direct",
                "MY Transport Sector Factor 2024", "MY"
        ));

        // Rideshare: Carpool / rideshare (2-passenger average allocation)
        map.put("rideshare", new EmissionFactor(
                "rideshare", "rideshare-v1", 0.086,
                "kg_co2e_per_km", "direct",
                "DEFRA 2024 Carpool Standard", "MY"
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
            case "rideshare": return "Carpool / Rideshare";
            case "motorcycle": return "Motorcycle";
            case "car": return "Private Car";
            default: return mode.substring(0, 1).toUpperCase() + mode.substring(1);
        }
    }
}
