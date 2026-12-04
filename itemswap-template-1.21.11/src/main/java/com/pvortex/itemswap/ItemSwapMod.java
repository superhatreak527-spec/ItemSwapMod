package com.pvortex.itemswap;

import net.neoforged.fml.common.Mod;

@Mod(ItemSwapMod.MOD_ID)
public class ItemSwapMod {
    public static final String MOD_ID = "itemswap";

    public ItemSwapMod() {
        // All logic lives in SwapHandler (registered through @EventBusSubscriber).
    }
}
