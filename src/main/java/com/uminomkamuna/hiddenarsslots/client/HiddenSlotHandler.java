package com.uminomkamuna.hiddenarsslots.client;

import com.uminomkamuna.hiddenarsslots.HiddenArsSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = HiddenArsSlots.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class HiddenSlotHandler {
    private static int cursor = -1;
    private static Object lastMenu;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !isTableScreen(mc.screen)) {
            cursor = -1;
            lastMenu = null;
            return;
        }

        boolean next = HiddenSlotKeys.NEXT != null && HiddenSlotKeys.NEXT.consumeClick();
        boolean previous = HiddenSlotKeys.PREVIOUS != null && HiddenSlotKeys.PREVIOUS.consumeClick();
        if (!next && !previous) return;

        try {
            Object menu = getMenu(mc.screen);
            if (menu != lastMenu) {
                lastMenu = menu;
                cursor = -1;
            }

            Object slot = menu.getClass().getMethod("getSpellBookSlot").invoke(menu);
            ItemStack book = (ItemStack) slot.getClass().getMethod("getItem").invoke(slot);
            if (book.isEmpty()) {
                message(mc, "Hidden Ars Slots: put the spellbook in the table first.");
                return;
            }

            Class<?> containerClass = Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Object container = containerClass.getMethod("get", ItemStack.class).invoke(null, book);
            if (container == null) {
                message(mc, "Hidden Ars Slots: no Iron's spell container found.");
                return;
            }

            int max = (Integer) containerClass.getMethod("getMaxSpellCount").invoke(container);
            Method getSpellAtIndex = containerClass.getMethod("getSpellAtIndex", int.class);
            List<Integer> proxySlots = new ArrayList<>();
            for (int i = 15; i < max; i++) {
                Object spellData = getSpellAtIndex.invoke(container, i);
                if (spellData == null) continue;
                Object spell = spellData.getClass().getMethod("getSpell").invoke(spellData);
                if (spell != null && spell.getClass().getName().equals("com.otectus.arsnspells.spell.irons.ArsCrossProxySpell")) {
                    proxySlots.add(i);
                }
            }

            if (proxySlots.isEmpty()) {
                message(mc, "Hidden Ars Slots: no Ars proxy slots found beyond the table's 15 visible slots (book capacity: " + max + ").");
                return;
            }

            if (next) cursor = Math.floorMod(cursor + 1, proxySlots.size());
            else cursor = cursor < 0 ? proxySlots.size() - 1 : Math.floorMod(cursor - 1, proxySlots.size());

            int actualSlotIndex = proxySlots.get(cursor);
            int containerId = menu.getClass().getField("containerId").getInt(menu);
            mc.gameMode.handleInventoryButtonClick(containerId, actualSlotIndex);
            message(mc, "Hidden Ars Slots: selected hidden Ars slot " + (actualSlotIndex + 1) + " (" + (cursor + 1) + "/" + proxySlots.size() + "). Its scroll should appear in the output slot.");
        } catch (Throwable error) {
            String detail = error.getClass().getSimpleName();
            if (error.getCause() != null) detail += " (" + error.getCause().getClass().getSimpleName() + ")";
            message(mc, "Hidden Ars Slots error: " + detail);
        }
    }

    private static void message(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }

    private static boolean isTableScreen(Object screen) {
        if (screen == null) return false;
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals("io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableScreen")) return true;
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
