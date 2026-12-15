package com.clickfeeder;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Filters narrow Minecraft's feeding rules. Only an explicit pair adds a new interaction. */
public final class FeedRules {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClickFeeder.MOD_ID);

    private final Predicate<EntityType<?>> entities;
    private final Predicate<Item> foods;
    private final List<ExtraPair> extraPairs = new ArrayList<>();

    private record ExtraPair(Predicate<EntityType<?>> entity, Predicate<Item> food) {}

    FeedRules(Settings settings) {
        entities = compile(BuiltInRegistries.ENTITY_TYPE, settings.entities);
        foods = compile(BuiltInRegistries.ITEM, settings.foods);
        for (String entry : settings.extraPairs) {
            String[] pair = parsePair(entry);
            if (pair == null) {
                LOGGER.warn("Ignoring invalid ClickFeeder pair '{}'", entry);
                continue;
            }
            extraPairs.add(new ExtraPair(
                compile(BuiltInRegistries.ENTITY_TYPE, List.of(pair[0])),
                compile(BuiltInRegistries.ITEM, List.of(pair[1]))
            ));
        }
    }

    boolean allowsFood(ItemStack stack) {
        return !stack.isEmpty() && foods.test(stack.getItem());
    }

    boolean canFeed(Mob mob, ItemStack stack) {
        if (!entities.test(mob.getType()) || !allowsFood(stack)) {
            return false;
        }
        if (mob instanceof Animal animal && animal.isFood(stack)) {
            return true;
        }
        for (ExtraPair pair : extraPairs) {
            if (pair.entity.test(mob.getType()) && pair.food.test(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    private static <T> Predicate<T> compile(Registry<T> registry, List<String> entries) {
        if (entries.equals(Settings.UNRESTRICTED)) {
            return value -> true;
        }

        Set<T> values = new HashSet<>();
        Set<TagKey<T>> tags = new HashSet<>();
        for (String entry : entries) {
            Identifier id = parseId(entry);
            if (id == null) {
                LOGGER.warn("Ignoring invalid ClickFeeder filter '{}'", entry);
            } else if (entry.startsWith("#")) {
                tags.add(TagKey.create(registry.key(), id));
            } else {
                registry.getOptional(id).ifPresentOrElse(values::add,
                    () -> LOGGER.warn("Ignoring unknown ClickFeeder ID '{}' in {}", id, registry.key()));
            }
        }

        if (tags.isEmpty()) {
            return values::contains;
        }
        // Servers can replace tag membership after the config has been loaded.
        return value -> {
            if (values.contains(value)) {
                return true;
            }
            Holder<T> holder = registry.wrapAsHolder(value);
            for (TagKey<T> tag : tags) {
                if (holder.is(tag)) {
                    return true;
                }
            }
            return false;
        };
    }

    public static boolean isValidFilter(String entry) {
        return "*".equals(entry) || parseId(entry) != null;
    }

    public static boolean isValidPair(String entry) {
        return parsePair(entry) != null;
    }

    private static String[] parsePair(String entry) {
        String[] parts = entry.split("=", -1);
        if (parts.length != 2) {
            return null;
        }
        parts[0] = parts[0].trim();
        parts[1] = parts[1].trim();
        return parseId(parts[0]) != null && parseId(parts[1]) != null ? parts : null;
    }

    private static Identifier parseId(String entry) {
        String value = entry.startsWith("#") ? entry.substring(1) : entry;
        if (value.isEmpty() || value.startsWith(":") || value.endsWith(":")) {
            return null;
        }
        return Identifier.tryParse(value);
    }
}
