package com.uminomkamuna.hiddenarsslots;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(HiddenArsSlots.MODID)
public final class HiddenArsSlots {
    public static final String MODID = "hiddenarsslots";

    public HiddenArsSlots() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(com.uminomkamuna.hiddenarsslots.client.HiddenSlotHandler::onClientTick);
        }
    }
}
