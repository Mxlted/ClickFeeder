package com.clickfeeder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Default contents of the feeding whitelists.
 *
 * <p>The entity list contains the vanilla animals. Entries are filtered against the running
 * registries, so an id added or removed by another Minecraft version is simply skipped. The food
 * list is the union of the vanilla {@code *_food} item tags used for breeding or growth;
 * poisonous-parrot food and piglin food are deliberately excluded because they are not breeding food.
 */
public final class VanillaDefaults {
    private static final List<String> ENTITIES = List.of(
        "minecraft:armadillo",
        "minecraft:axolotl",
        "minecraft:bee",
        "minecraft:camel",
        "minecraft:camel_husk",
        "minecraft:cat",
        "minecraft:chicken",
        "minecraft:cow",
        "minecraft:donkey",
        "minecraft:fox",
        "minecraft:frog",
        "minecraft:goat",
        "minecraft:happy_ghast",
        "minecraft:hoglin",
        "minecraft:horse",
        "minecraft:llama",
        "minecraft:mooshroom",
        "minecraft:mule",
        "minecraft:nautilus",
        "minecraft:ocelot",
        "minecraft:panda",
        "minecraft:parrot",
        "minecraft:pig",
        "minecraft:polar_bear",
        "minecraft:rabbit",
        "minecraft:sheep",
        "minecraft:skeleton_horse",
        "minecraft:sniffer",
        "minecraft:strider",
        "minecraft:trader_llama",
        "minecraft:turtle",
        "minecraft:wolf",
        "minecraft:zombie_horse",
        "minecraft:zombie_nautilus"
    );

    private static final List<String> FOODS = List.of(
        "minecraft:allium",
        "minecraft:apple",
        "minecraft:azure_bluet",
        "minecraft:bamboo",
        "minecraft:beef",
        "minecraft:beetroot",
        "minecraft:beetroot_seeds",
        "minecraft:blue_orchid",
        "minecraft:cactus",
        "minecraft:cactus_flower",
        "minecraft:carrot",
        "minecraft:cherry_leaves",
        "minecraft:chicken",
        "minecraft:chorus_flower",
        "minecraft:cod",
        "minecraft:cod_bucket",
        "minecraft:cooked_beef",
        "minecraft:cooked_chicken",
        "minecraft:cooked_cod",
        "minecraft:cooked_mutton",
        "minecraft:cooked_porkchop",
        "minecraft:cooked_rabbit",
        "minecraft:cooked_salmon",
        "minecraft:cornflower",
        "minecraft:crimson_fungus",
        "minecraft:dandelion",
        "minecraft:enchanted_golden_apple",
        "minecraft:flowering_azalea",
        "minecraft:flowering_azalea_leaves",
        "minecraft:glow_berries",
        "minecraft:golden_apple",
        "minecraft:golden_carrot",
        "minecraft:hay_block",
        "minecraft:lilac",
        "minecraft:lily_of_the_valley",
        "minecraft:mangrove_propagule",
        "minecraft:melon_seeds",
        "minecraft:mutton",
        "minecraft:open_eyeblossom",
        "minecraft:orange_tulip",
        "minecraft:oxeye_daisy",
        "minecraft:peony",
        "minecraft:pink_petals",
        "minecraft:pink_tulip",
        "minecraft:pitcher_plant",
        "minecraft:pitcher_pod",
        "minecraft:poppy",
        "minecraft:porkchop",
        "minecraft:potato",
        "minecraft:pufferfish",
        "minecraft:pufferfish_bucket",
        "minecraft:pumpkin_seeds",
        "minecraft:rabbit",
        "minecraft:rabbit_foot",
        "minecraft:rabbit_stew",
        "minecraft:red_mushroom",
        "minecraft:red_tulip",
        "minecraft:rose_bush",
        "minecraft:rotten_flesh",
        "minecraft:salmon",
        "minecraft:salmon_bucket",
        "minecraft:seagrass",
        "minecraft:slime_ball",
        "minecraft:snowball",
        "minecraft:spider_eye",
        "minecraft:spore_blossom",
        "minecraft:sugar",
        "minecraft:sunflower",
        "minecraft:sweet_berries",
        "minecraft:torchflower",
        "minecraft:torchflower_seeds",
        "minecraft:tropical_fish",
        "minecraft:tropical_fish_bucket",
        "minecraft:warped_fungus",
        "minecraft:wheat",
        "minecraft:wheat_seeds",
        "minecraft:white_tulip",
        "minecraft:wildflowers",
        "minecraft:wither_rose"
    );

    private VanillaDefaults() {
    }

    public static List<String> entityIds() {
        return existingEntries(ENTITIES, true);
    }

    public static List<String> foodIds() {
        return existingEntries(FOODS, false);
    }

    private static List<String> existingEntries(List<String> entries, boolean entities) {
        List<String> existing = new ArrayList<>(entries.size());
        for (String entry : entries) {
            Identifier id = Identifier.tryParse(entry);
            if (id == null) {
                continue;
            }
            if (entities ? BuiltInRegistries.ENTITY_TYPE.containsKey(id) : BuiltInRegistries.ITEM.containsKey(id)) {
                existing.add(entry);
            }
        }
        return existing;
    }
}
