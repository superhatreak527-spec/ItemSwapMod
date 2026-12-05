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
import java.util.*;

@EventBusSubscriber(modid = ItemSwapMod.MOD_ID)
public class SwapHandler {
    private static final Set<String> BAD = Set.of("air","barrier","light","bedrock","command_block","chain_command_block","repeating_command_block","command_block_minecart","structure_block","structure_void","jigsaw","debug_stick","knowledge_book","spawner","trial_spawner","vault","reinforced_deepslate","end_portal_frame","budding_amethyst","petrified_oak_slab","test_block","test_instance_block");
    private static boolean run = false;
    private static int maxT = 600, left = 600;
    private static List<Item> pool = null;

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        if (!run) return;
        MinecraftServer s = e.getServer();
        if (--left <= 0) {
            swapAll(s);
            left = maxT;
            return;
        }
        if (left % 20 == 0) {
            int sec = (left + 19) / 20;
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                p.displayClientMessage(Component.literal("⏱ " + sec + "s"), true);
                if (sec <= 3) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 1f, 1.5f);
            }
        }
    }

    private static void swapAll(MinecraftServer s) {
        if (pool == null) {
            pool = new ArrayList<>();
            FeatureFlagSet f = s.overworld().enabledFeatures();
            for (Item i : BuiltInRegistries.ITEM)
                if (!BAD.contains(BuiltInRegistries.ITEM.getKey(i).getPath()) && i.isEnabled(f)) pool.add(i);
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            Inventory inv = p.getInventory();
            RandomSource r = p.getRandom();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack old = inv.getItem(i);
                if (old.isEmpty()) continue;
                Item it = pool.get(r.nextInt(pool.size()));
                inv.setItem(i, new ItemStack(it, Math.max(1, Math.min(old.getCount(), it.getDefaultMaxStackSize()))));
            }
            p.containerMenu.broadcastChanges();
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 1f, 0.6f);
            p.displayClientMessage(Component.literal("🔀 SWAP!"), true);
        }
    }

    @SubscribeEvent
    public static void onCmd(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("itemswap")
            .then(Commands.literal("start").executes(c -> { run = true; left = maxT; c.getSource().sendSuccess(() -> Component.literal("Started"), true); return 1; }))
            .then(Commands.literal("stop").executes(c -> { run = false; c.getSource().sendSuccess(() -> Component.literal("Stopped"), true); return 1; }))
            .then(Commands.literal("now").executes(c -> { swapAll(c.getSource().getServer()); return 1; }))
            .then(Commands.literal("interval").then(Commands.argument("sec", IntegerArgumentType.integer(5, 3600)).executes(c -> { maxT = IntegerArgumentType.getInteger(c, "sec") * 20; left = maxT; c.getSource().sendSuccess(() -> Component.literal("Set!"), true); return 1; }))));
    }
}
