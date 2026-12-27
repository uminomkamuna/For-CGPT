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

@EventBusSubscriber(modid = HiddenArsSlots.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class HiddenSlotHandler {
    private static final String TABLE_SCREEN = "io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableScreen";
    private static int selected = -1;
    private static Object lastMenu;
    private static boolean announced;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !isTableScreen(mc.screen)) {
            selected = -1;
            lastMenu = null;
            announced = false;
            return;
        }

        if (!announced) {
            mc.player.displayClientMessage(Component.literal("Hidden Ars Slots: Inscription Table detected. Press [ or ] to select a slot."), true);
            announced = true;
        }

        boolean next = HiddenSlotKeys.NEXT != null && HiddenSlotKeys.NEXT.consumeClick();
        boolean previous = HiddenSlotKeys.PREVIOUS != null && HiddenSlotKeys.PREVIOUS.consumeClick();
        if (!next && !previous) return;

        try {
            Object menu = getMenu(mc.screen);
            if (menu != lastMenu) {
                lastMenu = menu;
                selected = -1;
            }

            Object slot = menu.getClass().getMethod("getSpellBookSlot").invoke(menu);
            ItemStack book = (ItemStack) slot.getClass().getMethod("getItem").invoke(slot);
            if (book.isEmpty()) {
                mc.player.displayClientMessage(Component.literal("Hidden Ars Slots: put the spellbook in the table's book slot first."), true);
                return;
            }

            Class<?> containerClass = Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Method getContainer = containerClass.getMethod("get", ItemStack.class);
            Object container = getContainer.invoke(null, book);
            if (container == null) {
                mc.player.displayClientMessage(Component.literal("Hidden Ars Slots: this book has no Iron's spell container."), true);
                return;
            }

            int count = (Integer) containerClass.getMethod("getMaxSpellCount").invoke(container);
            if (count <= 0) {
                mc.player.displayClientMessage(Component.literal("Hidden Ars Slots: the book reports 0 selectable slots."), true);
                return;
            }

            selected = Math.floorMod(selected + (next ? 1 : -1), count);
            int containerId = menu.getClass().getField("containerId").getInt(menu);
            mc.gameMode.handleInventoryButtonClick(containerId, selected);
            mc.player.displayClientMessage(Component.literal("Hidden Ars Slots: selected slot " + (selected + 1) + " / " + count + ". Check the table's output slot."), true);
        } catch (Throwable error) {
            String detail = error.getClass().getSimpleName();
            if (error.getCause() != null) detail += " (" + error.getCause().getClass().getSimpleName() + ")";
            mc.player.displayClientMessage(Component.literal("Hidden Ars Slots error: " + detail), true);
        }
    }

    private static boolean isTableScreen(Object screen) {
        if (screen == null) return false;
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals(TABLE_SCREEN)) return true;
        }
        return false;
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
