package com.uminomkamuna.hiddenarsslots.client;

import com.uminomkamuna.hiddenarsslots.HiddenArsSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = HiddenArsSlots.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class HiddenSlotHandler {
    private static int cursor = -1;
    private static Object lastMenu;

    @SubscribeEvent
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!isTableScreen(event.getScreen())) return;

        boolean next = HiddenSlotKeys.NEXT != null
                && HiddenSlotKeys.NEXT.matches(event.getKeyCode(), event.getScanCode());
        boolean previous = HiddenSlotKeys.PREVIOUS != null
                && HiddenSlotKeys.PREVIOUS.matches(event.getKeyCode(), event.getScanCode());
        if (!next && !previous) return;

        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null) return;

        try {
            Object menu = getMenu(event.getScreen());
            if (menu != lastMenu) {
                lastMenu = menu;
                cursor = -1;
            }

            Object slot = invokeNoArgs(menu, "getSpellBookSlot");
            ItemStack book = (ItemStack) invokeNoArgs(slot, "getItem");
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
            int emptyHiddenSlots = 0;
            for (int i = 15; i < max; i++) {
                Object spellData = getSpellAtIndex.invoke(container, i);
                if (spellData == null) {
                    emptyHiddenSlots++;
                    continue;
                }
                Object spell = invokeNoArgs(spellData, "getSpell");
                if (spell != null && spell.getClass().getName().equals(
                        "com.otectus.arsnspells.spell.irons.ArsCrossProxySpell")) {
                    proxySlots.add(i);
                }
            }

            if (proxySlots.isEmpty()) {
                message(mc, "Hidden Ars Slots: no Ars proxy found after slot 15 (book capacity: " + max + ").");
                return;
            }

            if (next) cursor = Math.floorMod(cursor + 1, proxySlots.size());
            else cursor = cursor < 0 ? proxySlots.size() - 1 : Math.floorMod(cursor - 1, proxySlots.size());

            int selected = proxySlots.get(cursor);
            int containerId = getIntField(menu, "containerId");
            mc.gameMode.handleInventoryButtonClick(containerId, selected);
            message(mc, "Selected hidden Ars slot " + (selected + 1) + " (" + (cursor + 1) + "/" + proxySlots.size()
                    + "). Capacity: " + max + " slots; empty hidden slots: " + emptyHiddenSlots + ".");
        } catch (Throwable error) {
            Throwable cause = error.getCause() == null ? error : error.getCause();
            message(mc, "Hidden Ars Slots error: " + cause.getClass().getSimpleName()
                    + (cause.getMessage() == null ? "" : ": " + cause.getMessage()));
        }
    }

    private static Object invokeNoArgs(Object target, String name) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Method method = type.getDeclaredMethod(name);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static int getIntField(Object target, String name) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.getInt(target);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static void message(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Hidden Ars Slots] " + text), false);
    }

    private static boolean isTableScreen(Object screen) {
        if (screen == null) return false;
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals("io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableScreen")) return true;
        }
        return false;
    }

    private static Object getMenu(Object screen) throws Exception {
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("menu");
                field.setAccessible(true);
                return field.get(screen);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException("menu");
    }
}
