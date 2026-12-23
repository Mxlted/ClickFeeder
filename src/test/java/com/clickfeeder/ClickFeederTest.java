package com.clickfeeder;

import com.google.gson.Gson;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClickFeederTest {
    @BeforeAll
    static void loadVanillaTags() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var vanilla = ServerPacksSource.createVanillaTrustedRepository();
        vanilla.reload();
        vanilla.setSelected(List.of("vanilla"));
        try (var packs = new MultiPackResourceManager(PackType.SERVER_DATA, vanilla.openAllSelected())) {
            TagLoader.loadTagsForExistingRegistries(packs, registries).forEach(Registry.PendingTags::apply);
            var synced = RegistryDataLoader.load(packs, registries.listRegistries().toList(),
                RegistryDataLoader.SYNCHRONIZED_REGISTRIES, Runnable::run).join();
            var lookup = HolderLookup.Provider.create(Stream.concat(registries.listRegistries(), synced.listRegistries()));
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookup).forEach(components -> components.apply());
        }
    }

    private final Settings settings = new Settings();
    private final Pig pig = mob(Pig.class, "pig");
    private final Cow cow = mob(Cow.class, "cow");

    private static <T extends Mob> T mob(Class<T> type, String id) {
        T mob = mock(type);
        doReturn(BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id)).orElseThrow()).when(mob).getType();
        when(mob.getUUID()).thenReturn(UUID.randomUUID());
        when(mob.isAlive()).thenReturn(true);
        if (mob instanceof Animal animal) {
            // Use the game's food check, including the running version's food tags.
            doCallRealMethod().when(animal).isFood(any(ItemStack.class));
            when(animal.canFallInLove()).thenReturn(true);
        }
        return mob;
    }

    @Test
    void legacyConfigUsesEachAnimalsOwnFoods() {
        Settings old = new Gson().fromJson("{\"feedRadius\":3}", Settings.class);
        old.validate();
        FeedRules rules = new FeedRules(old);
        assertEquals(3, old.feedRadius);
        assertTrue(rules.canFeed(pig, new ItemStack(Items.CARROT)));
        assertTrue(rules.canFeed(pig, new ItemStack(Items.POTATO)));
        assertFalse(rules.canFeed(pig, new ItemStack(Items.WHEAT)));
        assertTrue(rules.canFeed(cow, new ItemStack(Items.WHEAT)));
        assertFalse(rules.canFeed(cow, new ItemStack(Items.POTATO)));
        assertFalse(rules.canFeed(cow, ItemStack.EMPTY));
    }

    @Test
    void idsAndTagsNarrowTheNormalFoodCheck() {
        settings.entities = List.of("#minecraft:can_equip_saddle");
        settings.foods = List.of("#minecraft:pig_food", "minecraft:wheat");
        FeedRules rules = new FeedRules(settings);
        assertTrue(rules.canFeed(pig, new ItemStack(Items.POTATO)));
        assertFalse(rules.canFeed(pig, new ItemStack(Items.WHEAT)));
        assertFalse(rules.canFeed(cow, new ItemStack(Items.WHEAT)));

        settings.entities = List.of("minecraft:pig");
        settings.foods = List.of("minecraft:carrot");
        rules = new FeedRules(settings);
        assertTrue(rules.canFeed(pig, new ItemStack(Items.CARROT)));
        assertFalse(rules.canFeed(pig, new ItemStack(Items.POTATO)));
    }

    @Test
    void extraPairsAreExplicitAndRespectBothFilters() {
        Mob villager = mob(Mob.class, "villager");
        ItemStack bread = new ItemStack(Items.BREAD);
        assertFalse(new FeedRules(settings).canFeed(villager, bread));
        settings.extraPairs = List.of("minecraft:villager = minecraft:bread", "minecraft:pig=#minecraft:cow_food");
        FeedRules rules = new FeedRules(settings);
        assertTrue(rules.canFeed(villager, bread));
        assertTrue(rules.canFeed(pig, new ItemStack(Items.WHEAT)));
        assertFalse(rules.canFeed(pig, bread));
        assertFalse(rules.canFeed(villager, new ItemStack(Items.WHEAT)));
        settings.foods = List.of("minecraft:carrot");
        assertFalse(new FeedRules(settings).canFeed(villager, bread));
        settings.entities = List.of("minecraft:pig");
        settings.foods = List.of("minecraft:bread");
        assertFalse(new FeedRules(settings).canFeed(villager, bread));
    }

    @Test
    void emptyOrInvalidFiltersNeverEnableEverything() {
        settings.entities = List.of();
        settings.validate();
        assertFalse(new FeedRules(settings).canFeed(pig, new ItemStack(Items.CARROT)));
        settings.entities = List.of("minecraft:pig");
        settings.foods = List.of();
        settings.validate();
        assertFalse(new FeedRules(settings).canFeed(pig, new ItemStack(Items.CARROT)));
        settings.foods = List.of("bad id", "#", "missing:item");
        assertFalse(new FeedRules(settings).canFeed(pig, new ItemStack(Items.CARROT)));
    }

    @Test
    void invalidPairsCannotTurnIntoBroadOverrides() {
        settings.extraPairs = List.of("*=wheat", "pig=*", "pig=", "=wheat", "pig=wheat=bread", "#=wheat");
        for (String pair : settings.extraPairs) {
            assertFalse(FeedRules.isValidPair(pair), pair);
        }
        assertFalse(new FeedRules(settings).canFeed(pig, new ItemStack(Items.WHEAT)));
        assertFalse(FeedRules.isValidFilter("minecraft:"));
        assertFalse(FeedRules.isValidFilter("#"));
    }

    @Test
    void normalizesConfigAndKeepsEditorChangesSeparate() {
        Settings loaded = new Gson().fromJson("""
            {"entities":[null, " pig ", "pig", ""], "foods":null, "extraPairs":[" pig=wheat "]}
            """, Settings.class);
        loaded.validate();
        Settings edited = loaded.copy();
        edited.entities.clear();
        edited.foods.clear();
        edited.extraPairs.clear();
        assertEquals(List.of("pig"), loaded.entities);
        assertEquals(List.of("*"), loaded.foods);
        assertEquals(List.of("pig=wheat"), loaded.extraPairs);
    }

    @Test
    void savesReadablePairsAndRefreshesRulesOnLoadAndSave(@TempDir Path directory) throws IOException {
        Path path = directory.resolve("config/clickfeeder.json");
        ItemStack wheat = new ItemStack(Items.WHEAT);
        SettingsStore.load(path);
        assertFalse(SettingsStore.rules().canFeed(pig, wheat));
        settings.extraPairs.add("minecraft:pig=minecraft:wheat");
        SettingsStore.save(path, settings);
        assertTrue(SettingsStore.rules().canFeed(pig, wheat));
        assertTrue(Files.readString(path).contains("minecraft:pig=minecraft:wheat"));

        SettingsStore.load(path);
        assertTrue(SettingsStore.rules().canFeed(pig, wheat));
        Files.writeString(path, "{\"entities\":[]}");
        SettingsStore.load(path);
        assertFalse(SettingsStore.rules().canFeed(pig, wheat));
        assertFalse(SettingsStore.rules().canFeed(cow, wheat));
    }

    @Test
    void closerPigDoesNotUseUpTheOnlyAttemptForWheat() {
        Herd herd = new Herd(new ItemStack(Items.WHEAT), pig, cow);
        when(cow.distanceToSqr(herd.player)).thenReturn(4.0);
        assertSame(InteractionResult.FAIL, herd.click());
        assertEquals(List.of(cow), herd.attempts);
    }

    @Test
    void leavesNormalItemUseAloneWithNoCompatibleAnimal() {
        Herd herd = new Herd(new ItemStack(Items.CARROT), cow);
        assertSame(InteractionResult.PASS, herd.click());
        assertTrue(herd.attempts.isEmpty());
    }

    @Test
    void rejectedInteractionStillCountsAgainstTheLimit() {
        Cow nearer = mob(Cow.class, "cow");
        Herd herd = new Herd(new ItemStack(Items.WHEAT, 16), cow, nearer);
        when(cow.distanceToSqr(herd.player)).thenReturn(4.0);
        settings.maxFeedsPerClick = 1;
        herd.result = InteractionResult.PASS;
        herd.click();
        assertEquals(List.of(nearer), herd.attempts);
    }

    @Test
    void creativeCanFeedMultiplePigsWithOnePotato() {
        Pig other = mob(Pig.class, "pig");
        Herd herd = new Herd(new ItemStack(Items.POTATO), pig, other);
        when(herd.player.hasInfiniteMaterials()).thenReturn(true);
        herd.click();
        assertEquals(List.of(pig, other), herd.attempts);
    }

    @Test
    void extraPairsStillRequireReachVisibilityAndBabyPermission() {
        settings.extraPairs = List.of("pig=wheat");
        Herd herd = new Herd(new ItemStack(Items.WHEAT), pig);
        when(pig.isBaby()).thenReturn(true);
        when(pig.canAgeUp()).thenReturn(true);
        assertSame(InteractionResult.PASS, herd.click());
        settings.feedBabies = true;
        when(herd.player.hasLineOfSight(pig)).thenReturn(false, true);
        assertSame(InteractionResult.PASS, herd.click());
        when(herd.player.isWithinEntityInteractionRange(pig, 0.0)).thenReturn(false, true);
        assertSame(InteractionResult.PASS, herd.click());
        herd.click();
        assertEquals(List.of(pig), herd.attempts);
    }

    @Test
    void adultCooldownExpiresAfterFortyTicks() {
        Herd herd = new Herd(new ItemStack(Items.CARROT, 5), pig);
        when(herd.world.getGameTime()).thenReturn(100L, 139L, 140L);
        herd.click();
        assertSame(InteractionResult.PASS, herd.click());
        herd.click();
        assertEquals(List.of(pig, pig), herd.attempts);
    }

    @Test
    void slowClicksRotateThroughAHerdLargerThanTheLimit() {
        Cow near = mob(Cow.class, "cow");
        Cow middle = mob(Cow.class, "cow");
        Herd herd = new Herd(new ItemStack(Items.WHEAT, 64), cow, middle, near);
        when(middle.distanceToSqr(herd.player)).thenReturn(4.0);
        when(cow.distanceToSqr(herd.player)).thenReturn(9.0);
        when(herd.world.getGameTime()).thenReturn(100L, 160L, 220L);
        settings.maxFeedsPerClick = 2;
        herd.click();
        assertEquals(List.of(near, middle), herd.attempts);
        herd.click();
        assertEquals(List.of(near, middle, cow, near), herd.attempts);
        herd.click();
        // The middle cow has waited longest. The other two tie, so the nearer one goes next.
        assertEquals(List.of(near, middle, cow, near, middle, near), herd.attempts);
    }

    @Test
    void rejectedMobsAlsoGiveOthersATurn() {
        Mob near = mob(Mob.class, "villager");
        Mob far = mob(Mob.class, "villager");
        settings.extraPairs = List.of("villager=bread");
        settings.maxFeedsPerClick = 1;
        Herd herd = new Herd(new ItemStack(Items.BREAD, 5), far, near);
        when(far.distanceToSqr(herd.player)).thenReturn(4.0);
        when(herd.world.getGameTime()).thenReturn(100L, 101L);
        herd.result = InteractionResult.PASS;
        herd.click();
        herd.click();
        assertEquals(List.of(near, far), herd.attempts);
    }

    @Test
    void nearestFirstOrderReturnsAfterTheBreedingCooldown() {
        Cow near = mob(Cow.class, "cow");
        Herd herd = new Herd(new ItemStack(Items.WHEAT, 5), cow, near);
        when(cow.distanceToSqr(herd.player)).thenReturn(4.0);
        when(herd.world.getGameTime()).thenReturn(100L, 6100L);
        settings.maxFeedsPerClick = 1;
        herd.click();
        herd.click();
        assertEquals(List.of(near, near), herd.attempts);
    }

    private class Herd {
        final Level world = mock(Level.class);
        final LocalPlayer player = mock(LocalPlayer.class);
        final MultiPlayerGameMode gameMode = mock(MultiPlayerGameMode.class);
        final List<Mob> attempts = new ArrayList<>();
        InteractionResult result = InteractionResult.SUCCESS;

        Herd(ItemStack held, Mob... nearby) {
            Inventory inventory = mock(Inventory.class);
            when(inventory.getItem(anyInt())).thenAnswer(call -> (int) call.getArgument(0) == 0 ? held : ItemStack.EMPTY);
            when(player.getInventory()).thenReturn(inventory);
            when(player.getMainHandItem()).thenReturn(held);
            when(player.getBoundingBox()).thenReturn(new AABB(0, 0, 0, 1, 2, 1));
            when(player.hasLineOfSight(any(Mob.class))).thenReturn(true);
            when(player.isWithinEntityInteractionRange(any(Mob.class), eq(0.0))).thenReturn(true);
            when(world.getEntitiesOfClass(eq(Mob.class), any(AABB.class), any())).thenAnswer(call -> {
                Predicate<Mob> filter = call.getArgument(2);
                return new ArrayList<>(Stream.of(nearby).filter(filter).toList());
            });
            when(gameMode.interact(eq(player), any(Mob.class), any(EntityHitResult.class), eq(InteractionHand.MAIN_HAND)))
                .thenAnswer(call -> {
                    attempts.add(call.getArgument(1));
                    return result;
                });
        }

        InteractionResult click() {
            return ClickFeeder.feedNearby(world, player, gameMode, settings, new FeedRules(settings));
        }
    }
}
