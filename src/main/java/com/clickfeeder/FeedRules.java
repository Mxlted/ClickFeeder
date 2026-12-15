package com.clickfeeder;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Compiled form of the feeding whitelists.
 *
 * <p>An entry is either a registry id ({@code minecraft:pig}, {@code mymod:animal}) or a tag
 * ({@code #minecraft:pig_food}). An entity is fed only when its type is in the entity list and the
 * held item is in the food list; both lists are populated with the vanilla values by default, so
 * removing an entry disables that combination. The server is still the authority on whether the
 * interaction is accepted.
 */
public final class FeedRules {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClickFeeder.MOD_ID);
    private static final FeedRules EMPTY = new FeedRules(Set.of(), Set.of(), Set.of(), Set.of());

    private final Set<EntityType<?>> entities;
    private final Set<TagKey<EntityType<?>>> entityTags;
    private final Set<Item> foods;
    private final Set<TagKey<Item>> foodTags;

    private FeedRules(
        Set<EntityType<?>> entities,
        Set<TagKey<EntityType<?>>> entityTags,
        Set<Item> foods,
        Set<TagKey<Item>> foodTags
    ) {
        this.entities = entities;
        this.entityTags = entityTags;
        this.foods = foods;
        this.foodTags = foodTags;
    }

    public static FeedRules empty() {
        return EMPTY;
    }

    public static FeedRules compile(List<String> entityEntries, List<String> foodEntries) {
        if ((entityEntries == null || entityEntries.isEmpty()) && (foodEntries == null || foodEntries.isEmpty())) {
            return EMPTY;
        }

        Set<EntityType<?>> entities = new HashSet<>();
        Set<TagKey<EntityType<?>>> entityTags = new HashSet<>();
        for (String entry : entityEntries == null ? List.<String>of() : entityEntries) {
            Identifier id = parseEntry(entry, "entity");
            if (id == null) {
                continue;
            }
            if (isTag(entry)) {
                entityTags.add(TagKey.create(Registries.ENTITY_TYPE, id));
            } else if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                entities.add(BuiltInRegistries.ENTITY_TYPE.getValue(id));
            } else {
                LOGGER.warn("Unknown entity type '{}' in the ClickFeeder entity whitelist", id);
            }
        }

        Set<Item> foods = new HashSet<>();
        Set<TagKey<Item>> foodTags = new HashSet<>();
        for (String entry : foodEntries == null ? List.<String>of() : foodEntries) {
            Identifier id = parseEntry(entry, "food");
            if (id == null) {
                continue;
            }
            if (isTag(entry)) {
                foodTags.add(TagKey.create(Registries.ITEM, id));
            } else if (BuiltInRegistries.ITEM.containsKey(id)) {
                foods.add(BuiltInRegistries.ITEM.getValue(id));
            } else {
                LOGGER.warn("Unknown item '{}' in the ClickFeeder food whitelist", id);
            }
        }

        return new FeedRules(entities, entityTags, foods, foodTags);
    }

    public boolean canFeed(EntityType<?> type, ItemStack food) {
        return canFeedItem(type, food.getItem());
    }

    public boolean canFeedItem(EntityType<?> type, Item food) {
        return matchesEntityType(type) && matchesFoodItem(food);
    }

    private boolean matchesEntityType(EntityType<?> type) {
        if (entities.isEmpty() && entityTags.isEmpty()) {
            return false;
        }

        if (entities.contains(type)) {
            return true;
        }

        Holder<EntityType<?>> holder = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type);
        for (TagKey<EntityType<?>> tag : entityTags) {
            if (holder.is(tag)) {
                return true;
            }
        }

        return false;
    }

    private boolean matchesFoodItem(Item item) {
        if (foods.isEmpty() && foodTags.isEmpty()) {
            return false;
        }

        if (foods.contains(item)) {
            return true;
        }

        Holder<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(item);
        for (TagKey<Item> tag : foodTags) {
            if (holder.is(tag)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isTag(String entry) {
        return entry.startsWith("#");
    }

    private static Identifier parseEntry(String entry, String kind) {
        if (entry == null) {
            return null;
        }

        String value = isTag(entry) ? entry.substring(1) : entry;
        Identifier id = Identifier.tryParse(value);
        if (id == null) {
            LOGGER.warn("Ignoring invalid {} whitelist entry '{}'", kind, entry);
        }
        return id;
    }
}
