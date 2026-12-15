package com.clickfeeder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class Settings {
    private static final int MAX_WHITELIST_ENTRIES = 256;

    public boolean enabled = true;
    public int feedRadius = 5;
    public int maxFeedsPerClick = 20;
    public boolean switchHotbar = true;
    public boolean restockInventory = true;
    public boolean feedBabies = false;
    public boolean sneakBypass = false;
    public List<String> entities = null;
    public List<String> foods = null;

    public Settings copy() {
        Settings copy = new Settings();
        copy.enabled = enabled;
        copy.feedRadius = feedRadius;
        copy.maxFeedsPerClick = maxFeedsPerClick;
        copy.switchHotbar = switchHotbar;
        copy.restockInventory = restockInventory;
        copy.feedBabies = feedBabies;
        copy.sneakBypass = sneakBypass;
        copy.entities = entities == null ? null : new ArrayList<>(entities);
        copy.foods = foods == null ? null : new ArrayList<>(foods);
        return copy;
    }

    public void validate() {
        feedRadius = Math.clamp(feedRadius, 1, 8);
        maxFeedsPerClick = Math.clamp(maxFeedsPerClick, 1, 64);
        entities = entities == null ? VanillaDefaults.entityIds() : normalize(entities);
        foods = foods == null ? VanillaDefaults.foodIds() : normalize(foods);
    }

    private static List<String> normalize(List<String> entries) {
        if (entries == null) {
            return new ArrayList<>();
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
            if (unique.size() >= MAX_WHITELIST_ENTRIES) {
                break;
            }
        }
        return new ArrayList<>(unique);
    }
}
