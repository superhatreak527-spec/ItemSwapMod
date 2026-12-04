package com.pvortex.itemswap;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = ItemSwapMod.MOD_ID)
public class SwapHandler {

    // Items that would break the challenge or are creative-only.
    private static final Set<String> BLACKLIST = Set.of(
            "air", "barrier", "light", "bedrock", "command_block", "chain_command_block",
            "repeating_command_block", "command_block_minecart", "structure_block",
            "structure_void", "jigsaw", "debug_stick", "knowledge_book", "spawner",
            "trial_spawner", "vault", "reinforced_deepslate", "end_portal_frame",
            "budding_amethyst", "petrified_oak_slab", "test_block", "test_instance_block"
    );

    private static boolean running = false;
    private static int intervalTicks = 600; // 30 seconds
    private static int ticksLeft = 600;
    private static List<Item> pool = null;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!running) return;
        MinecraftServer server = event.getServer();

        ticksLeft--;

        if (ticksLeft <= 0) {
            swapAll(server);
            ticksLeft = intervalTicks;
            showTimer(server, false);
            return;
        }

        // Update the countdown once per second.
        if (ticksLeft % 20 == 0) {
            showTimer(server, true);
        }
    }

    private static void showTimer(MinecraftServer server, boolean tick) {
        int secs = (ticksLeft + 19) / 20;
        Component text = Component.literal("\u23F1 " + secs + "s");
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.displayClientMessage(text, true); // action bar
            if (tick && secs <= 3) {
                player.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 1.0f, 1.5f);
            }
        }
    }

    private static void swapAll(MinecraftServer server) {
        if (pool == null) pool = buildPool(server.overworld().enabledFeatures());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            swapInventory(player);
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 1.0f, 0.6f);
            player.displayClientMessage(Component.literal("\uD83D\uDD00 SWAP!"), true);
        }
    }

    private static void swapInventory(ServerPlayer player) {
        Inventory inv = player.getInventory();
        RandomSource random = player.getRandom();
        // Covers hotbar, main inventory, armor and offhand.
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack old = inv.getItem(i);
            if (old.isEmpty()) continue;
            Item item = pool.get(random.nextInt(pool.size()));
            int count = Math.min(old.getCount(), item.getDefaultMaxStackSize());
            inv.setItem(i, new ItemStack(item, Math.max(1, count)));
        }
        player.containerMenu.broadcastChanges();
    }

    private static List<Item> buildPool(FeatureFlagSet features) {
        List<Item> list = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (BLACKLIST.contains(path)) continue;
            if (!item.isEnabled(features)) continue;
            list.add(item);
        }
        return list;
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("itemswap")
                .then(Commands.literal("start").executes(ctx -> {
                    running = true;
                    ticksLeft = intervalTicks;
                    ctx.getSource().sendSuccess(() -> Component.literal("ItemSwap started (" + intervalTicks / 20 + "s)"), true);
                    return 1;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    running = false;
                    ctx.getSource().sendSuccess(() -> Component.literal("ItemSwap stopped"), true);
                    return 1;
                }))
                .then(Commands.literal("now").executes(ctx -> {
                    if (pool == null) pool = buildPool(ctx.getSource().getServer().overworld().enabledFeatures());
                    swapAll(ctx.getSource().getServer());
                    return 1;
                }))
                .then(Commands.literal("interval")
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 3600))
                                .executes(ctx -> {
                                    int secs = IntegerArgumentType.getInteger(ctx, "seconds");
                                    intervalTicks = secs * 20;
                                    ticksLeft = intervalTicks;
                                    ctx.getSource().sendSuccess(() -> Component.literal("Interval set to " + secs + "s"), true);
                                    return 1;
                                }))));
    }
}
