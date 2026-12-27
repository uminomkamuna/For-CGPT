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
    private static ItemStack selectedScrollPreview = ItemStack.EMPTY;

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
            selectedScrollPreview = getArsScrollPreview(book, selected);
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


    /**
     * Builds the real Ars scroll that the Inscription Table would return for this proxy.
     * Using the mod's own preview keeps the tooltip identical to hovering the extracted scroll.
     */
    private static ItemStack getArsScrollPreview(ItemStack book, int index) {
        try {
            Class<?> extraction = Class.forName(
                    "com.otectus.arsnspells.spell.irons.IronsTableExtraction");
            Object preview = extraction.getMethod("preview", ItemStack.class, int.class)
                    .invoke(null, book, index);
            if (preview == null || !((Boolean) preview.getClass().getMethod("ok").invoke(preview))) {
                return ItemStack.EMPTY;
            }
            Object result = preview.getClass().getMethod("result").invoke(preview);
            return result instanceof ItemStack stack ? stack.copy() : ItemStack.EMPTY;
        } catch (Throwable ignored) {
            // Slot navigation still works if a future Ars 'n' Spells version changes its preview API.
            return ItemStack.EMPTY;
        }
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (!isTableScreen(event.getScreen())) {
            selectedScrollPreview = ItemStack.EMPTY;
            lastMenu = null;
            cursor = -1;
            return;
        }
        if (selectedScrollPreview.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null || mc.level == null) return;

        // Draw directly over Iron's built-in lore page on the right side of the table.
        int left = (event.getScreen().width - 256) / 2;
        int top = (event.getScreen().height - 166) / 2;
        int x = left + 178;
        int y = top + 9;
        int width = 76;
        int bottom = top + 158;
        var graphics = event.getGuiGraphics();

        // Cover the default "No selection" page, then show the selected scroll's real item description.
        graphics.fill(left + 176, top + 6, left + 256, top + 160, 0xFFE8D9B5);
        graphics.fill(left + 176, top + 6, left + 256, top + 7, 0xFF806747);
        graphics.fill(left + 176, top + 159, left + 256, top + 160, 0xFF806747);

        List<Component> lines;
        try {
            lines = selectedScrollPreview.getTooltipLines(
                    net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player,
                    net.minecraft.world.item.TooltipFlag.NORMAL);
        } catch (Throwable ignored) {
            lines = List.of(selectedScrollPreview.getHoverName());
        }

        for (int i = 0; i < lines.size() && y + mc.font.lineHeight <= bottom; i++) {
            List<net.minecraft.util.FormattedCharSequence> wrapped = mc.font.split(lines.get(i), width);
            for (var wrappedLine : wrapped) {
                if (y + mc.font.lineHeight > bottom) break;
                graphics.drawString(mc.font, wrappedLine, x, y, i == 0 ? 0x322C2A : 0x4B4033, false);
                y += mc.font.lineHeight;
            }
            if (i == 0) y += 3;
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
