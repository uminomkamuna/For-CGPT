package com.uminomkamuna.hiddenarsslots.client;

import com.uminomkamuna.hiddenarsslots.HiddenArsSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@EventBusSubscriber(modid = HiddenArsSlots.MODID, value = Dist.CLIENT)
public final class HiddenSlotHandler {
    private static final String TABLE_SCREEN = "io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableScreen";
    private static int selected = 0;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen == null || !mc.screen.getClass().getName().equals(TABLE_SCREEN)) {
            selected = 0;
            return;
        }
        boolean next = HiddenSlotKeys.NEXT != null && HiddenSlotKeys.NEXT.consumeClick();
        boolean previous = HiddenSlotKeys.PREVIOUS != null && HiddenSlotKeys.PREVIOUS.consumeClick();
        if (!next && !previous) return;

        try {
            Object menu = getMenu(mc.screen);
            Object slot = menu.getClass().getMethod("getSpellBookSlot").invoke(menu);
            ItemStack book = (ItemStack) slot.getClass().getMethod("getItem").invoke(slot);
            Class<?> containerClass = Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Method getContainer = containerClass.getMethod("get", ItemStack.class);
            Object container = getContainer.invoke(null, book);
            Object allSpells = containerClass.getMethod("getAllSpells").invoke(container);
            int count = java.lang.reflect.Array.getLength(allSpells);
            if (count <= 0) return;

            selected = Math.floorMod(selected + (next ? 1 : -1), count);
            int containerId = menu.getClass().getField("containerId").getInt(menu);
            mc.gameMode.handleInventoryButtonClick(containerId, selected);
            mc.player.displayClientMessage(Component.literal("Inscription slot " + (selected + 1) + " / " + count + " — take the scroll from the output slot if present."), true);
        } catch (Throwable error) {
            mc.player.displayClientMessage(Component.literal("Hidden Ars Slot Selector: could not read the spellbook/menu. Check that Iron's Spellbooks is loaded and the Inscription Table is open."), true);
        }
    }

    private static Object getMenu(Object screen) throws Exception {
        Class<?> type = screen.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField("menu");
                field.setAccessible(true);
                return field.get(screen);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException("menu");
    }
}
