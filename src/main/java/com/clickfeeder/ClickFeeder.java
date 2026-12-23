package com.clickfeeder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ClickFeeder implements ClientModInitializer {
    public static final String MOD_ID = "clickfeeder";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final int HOTBAR_SIZE = Inventory.SELECTION_SIZE;
    private static final int INVENTORY_SIZE = Inventory.INVENTORY_SIZE;
    private static final long ADULT_FEED_RETRY_DELAY_TICKS = 40L;
    // Vanilla's five-minute breeding cooldown.
    private static final long ATTEMPT_MEMORY_TICKS = 6000L;
    private static final Map<UUID, Long> RECENT_ADULT_FEEDS = new HashMap<>();
    private static final Map<UUID, Long> LAST_ATTEMPTS = new HashMap<>();
    private static Level lastWorld;

    @Override
    public void onInitializeClient() {
        SettingsStore.load();
        LOGGER.info("ClickFeeder initializing...");

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (lastWorld != client.level || client.player == null) {
                resetFeedHistory(client.level);
            }
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (hand != InteractionHand.MAIN_HAND || !world.isClientSide()) {
                return InteractionResult.PASS;
            }

            if (!(player instanceof LocalPlayer localPlayer)) {
                return InteractionResult.PASS;
            }

            Settings settings = SettingsStore.get();
            if (!settings.enabled || (settings.sneakBypass && localPlayer.isShiftKeyDown())) {
                return InteractionResult.PASS;
            }

            Minecraft mc = Minecraft.getInstance();
            MultiPlayerGameMode gameMode = mc.gameMode;
            if (mc.player != localPlayer || gameMode == null || localPlayer.connection == null
                || gameMode.isSpectator() || !localPlayer.isAlive() || !mc.mouseHandler.isMouseGrabbed()
                || localPlayer.isUsingItem() || localPlayer.containerMenu != localPlayer.inventoryMenu) {
                return InteractionResult.PASS;
            }

            return feedNearby(world, localPlayer, gameMode, settings, SettingsStore.rules());
        });
    }

    static InteractionResult feedNearby(
        Level world, LocalPlayer player, MultiPlayerGameMode gameMode, Settings settings, FeedRules rules
    ) {
        ItemStack held = player.getMainHandItem();
        if (!rules.allowsFood(held)) {
            return InteractionResult.PASS;
        }

        if (lastWorld != world) {
            resetFeedHistory(world);
        }
        long gameTime = world.getGameTime();
        pruneFeedHistory(gameTime);

        AABB box = player.getBoundingBox().inflate(settings.feedRadius);
        List<Mob> mobs = world.getEntitiesOfClass(
            Mob.class,
            box,
            mob -> rules.canFeed(mob, held) && isTargetableMob(mob, player, settings, gameTime)
        );
        if (mobs.isEmpty()) {
            return InteractionResult.PASS;
        }
        // The client cannot see love mode or breeding cooldowns, so let untried mobs go
        // first. Otherwise the nearest ones use up every click in a large herd.
        mobs.sort(Comparator.<Mob>comparingLong(mob -> LAST_ATTEMPTS.getOrDefault(mob.getUUID(), Long.MIN_VALUE))
            .thenComparingDouble(mob -> mob.distanceToSqr(player)));

        Item foodItem = held.getItem();
        int[] foodCounts = snapshotFoodCounts(player.getInventory(), foodItem, settings);
        int limit = settings.maxFeedsPerClick;
        if (!player.hasInfiniteMaterials()) {
            limit = Math.min(limit, countAvailableFood(foodCounts));
        }
        int attempts = 0;
        for (Mob mob : mobs) {
            if (attempts >= limit) {
                break;
            }
            if (!isTargetableMob(mob, player, settings, gameTime)) {
                continue;
            }
            if (!ensureFoodInMainHand(player, gameMode, foodItem, foodCounts, settings)) {
                break;
            }
            // A restocked stack can have different item components.
            if (!rules.canFeed(mob, player.getMainHandItem())) {
                continue;
            }

            boolean adultFeedAttempt = mob instanceof Animal animal && !animal.isBaby();
            attempts++;
            LAST_ATTEMPTS.put(mob.getUUID(), gameTime);
            InteractionResult result = gameMode.interact(
                player, mob, new EntityHitResult(mob), InteractionHand.MAIN_HAND
            );
            if (result.consumesAction()) {
                noteFoodConsumed(player, foodCounts);
                if (adultFeedAttempt) {
                    RECENT_ADULT_FEEDS.put(mob.getUUID(), gameTime + ADULT_FEED_RETRY_DELAY_TICKS);
                }
            }
        }

        // Once an interaction was sent, suppress the separate use-item action even
        // when the client cannot predict how the server will handle a custom pair.
        return attempts == 0 ? InteractionResult.PASS : InteractionResult.FAIL;
    }

    private static boolean isTargetableMob(Mob mob, LocalPlayer player, Settings settings, long gameTime) {
        return mob.isAlive()
            && !mob.isRemoved()
            && mob.distanceToSqr(player) <= settings.feedRadius * settings.feedRadius
            && canUseFoodOn(mob, settings, gameTime)
            && player.isWithinEntityInteractionRange(mob, 0.0)
            && player.hasLineOfSight(mob);
    }

    private static boolean canUseFoodOn(Mob mob, Settings settings, long gameTime) {
        if (!(mob instanceof Animal animal)) {
            return true;
        }

        if (animal.isBaby()) {
            return settings.feedBabies && animal.canAgeUp();
        }

        // A client interaction is not server confirmation. Keep the retry window
        // short so a rejected feed does not block the animal for a full love cycle.
        return animal.canFallInLove()
            && !hasRecentAdultFeed(animal, gameTime);
    }

    private static int[] snapshotFoodCounts(Inventory inv, Item foodItem, Settings settings) {
        int[] foodCounts = new int[INVENTORY_SIZE];
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            if (i < HOTBAR_SIZE && i != inv.getSelectedSlot() && !settings.switchHotbar) {
                continue;
            }
            if (i >= HOTBAR_SIZE && !settings.restockInventory) {
                continue;
            }
            ItemStack stack = inv.getItem(i);
            if (isFoodStack(stack, foodItem)) {
                foodCounts[i] = stack.getCount();
            }
        }
        return foodCounts;
    }

    private static int countAvailableFood(int[] foodCounts) {
        int count = 0;
        for (int foodCount : foodCounts) {
            count += foodCount;
        }
        return count;
    }

    private static boolean ensureFoodInMainHand(
        LocalPlayer player,
        MultiPlayerGameMode gameMode,
        Item foodItem,
        int[] foodCounts,
        Settings settings
    ) {
        Inventory inv = player.getInventory();
        int selected = inv.getSelectedSlot();
        if (hasCountedFood(inv, selected, foodItem, foodCounts) && isFoodStack(player.getMainHandItem(), foodItem)) {
            return true;
        }

        int hotbarSlot = settings.switchHotbar ? findFoodInHotbar(inv, foodItem, foodCounts) : -1;
        if (hotbarSlot >= 0) {
            return switchToSlot(player, hotbarSlot) && isFoodStack(player.getMainHandItem(), foodItem);
        }

        if (!settings.restockInventory) {
            return false;
        }

        int inventorySlot = findFoodInInventory(inv, foodItem, foodCounts);
        if (inventorySlot < 0) {
            return false;
        }

        int targetHotbarSlot = selected;
        if (!swapInventoryToHotbar(player, gameMode, inventorySlot, targetHotbarSlot)) {
            return false;
        }
        swapFoodCounts(foodCounts, inventorySlot, targetHotbarSlot);

        if (!isFoodStack(inv.getItem(targetHotbarSlot), foodItem)) {
            return false;
        }

        return switchToSlot(player, targetHotbarSlot) && isFoodStack(player.getMainHandItem(), foodItem);
    }

    private static int findFoodInHotbar(Inventory inv, Item foodItem, int[] foodCounts) {
        int selected = inv.getSelectedSlot();

        if (hasCountedFood(inv, selected, foodItem, foodCounts)) {
            return selected;
        }

        for (int i = 0; i < HOTBAR_SIZE; i++) {
            if (i != selected && hasCountedFood(inv, i, foodItem, foodCounts)) {
                return i;
            }
        }

        return -1;
    }

    private static int findFoodInInventory(Inventory inv, Item foodItem, int[] foodCounts) {
        for (int i = HOTBAR_SIZE; i < INVENTORY_SIZE; i++) {
            if (hasCountedFood(inv, i, foodItem, foodCounts)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean switchToSlot(LocalPlayer player, int slot) {
        if (!isHotbarSlot(slot) || player.connection == null) {
            return false;
        }

        if (player.getInventory().getSelectedSlot() == slot) {
            return true;
        }

        player.getInventory().setSelectedSlot(slot);
        player.connection.send(new ServerboundSetCarriedItemPacket(slot));
        return player.getInventory().getSelectedSlot() == slot;
    }

    private static boolean swapInventoryToHotbar(
        LocalPlayer player,
        MultiPlayerGameMode gameMode,
        int inventorySlot,
        int hotbarSlot
    ) {
        if (inventorySlot < HOTBAR_SIZE || inventorySlot >= INVENTORY_SIZE || !isHotbarSlot(hotbarSlot)) {
            return false;
        }

        Inventory inv = player.getInventory();
        ItemStack sourceStack = inv.getItem(inventorySlot);
        if (sourceStack.isEmpty() || player.containerMenu != player.inventoryMenu) {
            return false;
        }

        int containerId = player.inventoryMenu.containerId;
        int containerSlot = inventorySlot;
        gameMode.handleContainerInput(containerId, containerSlot, hotbarSlot, ContainerInput.SWAP, player);
        return inv.getItem(hotbarSlot).getItem() == sourceStack.getItem();
    }

    private static boolean isFoodStack(ItemStack stack, Item foodItem) {
        return !stack.isEmpty() && stack.getItem() == foodItem;
    }

    private static boolean isHotbarSlot(int slot) {
        return Inventory.isHotbarSlot(slot);
    }

    private static boolean hasCountedFood(Inventory inv, int slot, Item foodItem, int[] foodCounts) {
        return slot >= 0
            && slot < INVENTORY_SIZE
            && foodCounts[slot] > 0
            && isFoodStack(inv.getItem(slot), foodItem);
    }

    private static void noteFoodConsumed(LocalPlayer player, int[] foodCounts) {
        if (player.hasInfiniteMaterials()) {
            return;
        }

        int selected = player.getInventory().getSelectedSlot();
        if (isHotbarSlot(selected) && foodCounts[selected] > 0) {
            foodCounts[selected]--;
        }
    }

    private static void swapFoodCounts(int[] foodCounts, int firstSlot, int secondSlot) {
        int firstCount = foodCounts[firstSlot];
        foodCounts[firstSlot] = foodCounts[secondSlot];
        foodCounts[secondSlot] = firstCount;
    }

    private static boolean hasRecentAdultFeed(Animal animal, long gameTime) {
        Long retryAfter = RECENT_ADULT_FEEDS.get(animal.getUUID());
        return retryAfter != null && retryAfter > gameTime;
    }

    private static void resetFeedHistory(Level world) {
        RECENT_ADULT_FEEDS.clear();
        LAST_ATTEMPTS.clear();
        lastWorld = world;
    }

    private static void pruneFeedHistory(long gameTime) {
        LAST_ATTEMPTS.values().removeIf(
            attempted -> attempted > gameTime || gameTime - attempted >= ATTEMPT_MEMORY_TICKS
        );
        Iterator<Map.Entry<UUID, Long>> iterator = RECENT_ADULT_FEEDS.entrySet().iterator();
        while (iterator.hasNext()) {
            long retryAfter = iterator.next().getValue();
            if (retryAfter <= gameTime || retryAfter - gameTime > ADULT_FEED_RETRY_DELAY_TICKS) {
                iterator.remove();
            }
        }
    }
}
