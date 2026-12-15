package com.clickfeeder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class Settings {
    public static final int MAX_FILTER_ENTRIES = 256;
    static final List<String> UNRESTRICTED = List.of("*");

    public boolean enabled = true;
    public int feedRadius = 5;
    public int maxFeedsPerClick = 20;
    public boolean switchHotbar = true;
    public boolean restockInventory = true;
    public boolean feedBabies = false;
    public boolean sneakBypass = false;
    public List<String> entities = new ArrayList<>(UNRESTRICTED);
    public List<String> foods = new ArrayList<>(UNRESTRICTED);
    public List<String> extraPairs = new ArrayList<>();

    public Settings copy() {
        Settings copy = new Settings();
        copy.enabled = enabled;
        copy.feedRadius = feedRadius;
        copy.maxFeedsPerClick = maxFeedsPerClick;
        copy.switchHotbar = switchHotbar;
        copy.restockInventory = restockInventory;
        copy.feedBabies = feedBabies;
        copy.sneakBypass = sneakBypass;
        copy.entities = new ArrayList<>(entities);
        copy.foods = new ArrayList<>(foods);
        copy.extraPairs = new ArrayList<>(extraPairs);
        return copy;
    }

    public void validate() {
        feedRadius = Math.clamp(feedRadius, 1, 8);
        maxFeedsPerClick = Math.clamp(maxFeedsPerClick, 1, 64);
        entities = normalize(entities, UNRESTRICTED);
        foods = normalize(foods, UNRESTRICTED);
        extraPairs = normalize(extraPairs, List.of());
    }

    private static List<String> normalize(List<String> entries, List<String> defaults) {
        if (entries == null) {
            return new ArrayList<>(defaults);
        }

        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String entry : entries) {
            if (entry == null) {
                continue;
            }
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            unique.add(trimmed);
            if (unique.size() >= MAX_FILTER_ENTRIES) {
                break;
            }
        }
        return new ArrayList<>(unique);
    }
}
