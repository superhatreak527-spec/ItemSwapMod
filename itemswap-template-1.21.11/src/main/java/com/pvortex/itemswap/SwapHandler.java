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

        if (ticksLeft % 20 == 0) {
            showTimer(server, true);
        }
    }

    private static void showTimer(MinecraftServer server, boolean tick) {
        int secs = (ticksLeft + 19) / 20;
        Component text = Component.literal("\u23F1 " + secs + "s");
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.displayClientMessage(text, true);
            if (tick && secs <= 3) {
                player.level().playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(),
                        SoundSource.MASTER,
                        1.0f, 1.5f
                );
            }
        }
    }

    private static void swapAll(MinecraftServer server) {
        if (pool == null) pool = buildPool(server.overworld().enabledFeatures());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            swapInventory(player);
            player.level().playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.MASTER,
                    1.0f, 0.6f
            );
            player.displayClientMessage(Component.literal("\uD83D\uDD00 SWAP!"), true);
