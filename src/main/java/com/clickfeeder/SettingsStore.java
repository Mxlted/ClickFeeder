package com.clickfeeder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class SettingsStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Logger LOGGER = LoggerFactory.getLogger("clickfeeder");
    private static Settings settings = new Settings();
    private static FeedRules rules;

    private SettingsStore() {
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("clickfeeder.json");
    }

    public static Settings get() {
        return settings;
    }

    static FeedRules rules() {
        return rules;
    }

    public static void load() {
        load(configFile());
    }

    static void load(Path path) {
        Settings loaded = read(path);
        loaded.validate();
        rules = new FeedRules(loaded);
        settings = loaded;
    }

    private static Settings read(Path path) {
        if (!Files.exists(path)) {
            return new Settings();
        }

        try (var reader = Files.newBufferedReader(path)) {
            Settings loaded = GSON.fromJson(reader, Settings.class);
            if (loaded == null) {
                throw new IllegalArgumentException("Empty settings");
            }
            return loaded;
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read {}, using default settings", path, e);
            return new Settings();
        }
    }

    public static void save(Settings updated) {
        save(configFile(), updated);
    }

    static void save(Path path, Settings updated) {
        Path temporary = null;
        try {
            Settings saved = updated.copy();
            saved.validate();
            FeedRules savedRules = new FeedRules(saved);
            Files.createDirectories(path.getParent());
            temporary = Files.createTempFile(path.getParent(), "clickfeeder-", ".tmp");
            Files.writeString(temporary, GSON.toJson(saved) + System.lineSeparator());
            try {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
            settings = saved;
            rules = savedRules;
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not save {}", path, e);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException e) {
                    LOGGER.warn("Could not remove temporary settings file", e);
                }
            }
        }
    }
}
