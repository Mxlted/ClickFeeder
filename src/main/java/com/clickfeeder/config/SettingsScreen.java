package com.clickfeeder.config;

import com.clickfeeder.FeedRules;
import com.clickfeeder.Settings;
import com.clickfeeder.SettingsStore;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

public final class SettingsScreen {
    private SettingsScreen() {
    }

    public static Screen create(Screen parent) {
        Settings settings = SettingsStore.get().copy();
        Settings defaults = new Settings();
        ConfigBuilder builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.translatable("clickfeeder.settings.title"))
            .setSavingRunnable(() -> SettingsStore.save(settings));
        var category = builder.getOrCreateCategory(Component.translatable("clickfeeder.settings.general"));
        var entries = builder.entryBuilder();

        category.addEntry(entries.startBooleanToggle(
                Component.translatable("clickfeeder.settings.enabled"), settings.enabled)
            .setDefaultValue(defaults.enabled)
            .setTooltip(Component.translatable("clickfeeder.settings.enabled.tooltip"))
            .setSaveConsumer(value -> settings.enabled = value)
            .build());

        category.addEntry(entries.startIntSlider(
                Component.translatable("clickfeeder.settings.feedRadius"), settings.feedRadius, 1, 8)
            .setDefaultValue(defaults.feedRadius)
            .setTooltip(Component.translatable("clickfeeder.settings.feedRadius.tooltip"))
            .setSaveConsumer(value -> settings.feedRadius = value)
            .build());

        category.addEntry(entries.startIntSlider(
                Component.translatable("clickfeeder.settings.maxFeedsPerClick"), settings.maxFeedsPerClick, 1, 64)
            .setDefaultValue(defaults.maxFeedsPerClick)
            .setTooltip(Component.translatable("clickfeeder.settings.maxFeedsPerClick.tooltip"))
            .setSaveConsumer(value -> settings.maxFeedsPerClick = value)
            .build());

        category.addEntry(entries.startBooleanToggle(
                Component.translatable("clickfeeder.settings.switchHotbar"), settings.switchHotbar)
            .setDefaultValue(defaults.switchHotbar)
            .setTooltip(Component.translatable("clickfeeder.settings.switchHotbar.tooltip"))
            .setSaveConsumer(value -> settings.switchHotbar = value)
            .build());

        category.addEntry(entries.startBooleanToggle(
                Component.translatable("clickfeeder.settings.restockInventory"), settings.restockInventory)
            .setDefaultValue(defaults.restockInventory)
            .setTooltip(Component.translatable("clickfeeder.settings.restockInventory.tooltip"))
            .setSaveConsumer(value -> settings.restockInventory = value)
            .build());

        category.addEntry(entries.startBooleanToggle(
                Component.translatable("clickfeeder.settings.feedBabies"), settings.feedBabies)
            .setDefaultValue(defaults.feedBabies)
            .setTooltip(Component.translatable("clickfeeder.settings.feedBabies.tooltip"))
            .setSaveConsumer(value -> settings.feedBabies = value)
            .build());

        category.addEntry(entries.startStrList(
                Component.translatable("clickfeeder.settings.entities"), settings.entities)
            .setDefaultValue(defaults.entities)
            .setTooltip(Component.translatable("clickfeeder.settings.entities.tooltip"))
            .setCellErrorSupplier(SettingsScreen::validateFilterEntry)
            .setErrorSupplier(SettingsScreen::validateFilter)
            .setExpanded(false)
            .setSaveConsumer(value -> settings.entities = value)
            .build());

        category.addEntry(entries.startStrList(
                Component.translatable("clickfeeder.settings.foods"), settings.foods)
            .setDefaultValue(defaults.foods)
            .setTooltip(Component.translatable("clickfeeder.settings.foods.tooltip"))
            .setCellErrorSupplier(SettingsScreen::validateFilterEntry)
            .setErrorSupplier(SettingsScreen::validateFilter)
            .setExpanded(false)
            .setSaveConsumer(value -> settings.foods = value)
            .build());

        category.addEntry(entries.startStrList(
                Component.translatable("clickfeeder.settings.extraPairs"), settings.extraPairs)
            .setDefaultValue(defaults.extraPairs)
            .setTooltip(Component.translatable("clickfeeder.settings.extraPairs.tooltip"))
            .setCellErrorSupplier(value -> FeedRules.isValidPair(value.trim())
                ? Optional.empty() : Optional.of(Component.translatable("clickfeeder.settings.extraPairs.invalid")))
            .setErrorSupplier(SettingsScreen::validateSize)
            .setExpanded(false)
            .setSaveConsumer(value -> settings.extraPairs = value)
            .build());

        category.addEntry(entries.startBooleanToggle(
                Component.translatable("clickfeeder.settings.sneakBypass"), settings.sneakBypass)
            .setDefaultValue(defaults.sneakBypass)
            .setTooltip(Component.translatable("clickfeeder.settings.sneakBypass.tooltip"))
            .setSaveConsumer(value -> settings.sneakBypass = value)
            .build());

        return builder.build();
    }

    private static Optional<Component> validateFilterEntry(String value) {
        return FeedRules.isValidFilter(value.trim())
            ? Optional.empty() : Optional.of(Component.translatable("clickfeeder.settings.whitelist.invalid"));
    }

    private static Optional<Component> validateFilter(List<String> entries) {
        if (entries.size() > 1 && entries.stream().anyMatch(entry -> entry.trim().equals("*"))) {
            return Optional.of(Component.translatable("clickfeeder.settings.whitelist.wildcard"));
        }
        return validateSize(entries);
    }

    private static Optional<Component> validateSize(List<String> entries) {
        return entries.size() <= Settings.MAX_FILTER_ENTRIES ? Optional.empty()
            : Optional.of(Component.translatable("clickfeeder.settings.whitelist.limit", Settings.MAX_FILTER_ENTRIES));
    }
}
