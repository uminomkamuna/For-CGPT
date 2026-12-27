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
    private static int selectedPreviewIndex = -1;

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
                selectedScrollPreview = ItemStack.EMPTY;
                selectedPreviewIndex = -1;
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
            selectedPreviewIndex = selected;
            setIntField(event.getScreen(), "selectedSpellIndex", -1);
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
            selectedPreviewIndex = -1;
            lastMenu = null;
            cursor = -1;
            return;
        }
        if (selectedScrollPreview.isEmpty() || selectedPreviewIndex < 15) return;

        // The vanilla screen updates this menu field whenever the player selects a
        // normal Iron's spell slot. Only keep our Ars panel while our hidden slot
        // is still the active selection; otherwise the native Iron lore page wins.
        try {
            if (getIntField(event.getScreen(), "selectedSpellIndex") != -1) {
                selectedScrollPreview = ItemStack.EMPTY;
                selectedPreviewIndex = -1;
                return;
            }
        } catch (Throwable ignored) {
            selectedScrollPreview = ItemStack.EMPTY;
            selectedPreviewIndex = -1;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null || mc.level == null) return;

        // Compact description panel: keep it within the upper lore-page area so it
        // never overlaps the scroll/output area underneath.
        int left = (event.getScreen().width - 256) / 2;
        int top = (event.getScreen().height - 166) / 2;
        int panelLeft = left + 176;
        int panelTop = top + 6;
        int panelRight = left + 256;
        int panelBottom = top + 100;
        var graphics = event.getGuiGraphics();

        graphics.fill(panelLeft, panelTop, panelRight, panelBottom, 0xFFE8D9B5);
        graphics.fill(panelLeft, panelTop, panelRight, panelTop + 1, 0xFF806747);
        graphics.fill(panelLeft, panelBottom - 1, panelRight, panelBottom, 0xFF806747);

        List<Component> lines;
        try {
            lines = selectedScrollPreview.getTooltipLines(
                    net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player,
                    net.minecraft.world.item.TooltipFlag.NORMAL);
        } catch (Throwable ignored) {
            lines = List.of(selectedScrollPreview.getHoverName());
        }

        // Scale the text to 75%, wrap against the correspondingly wider logical area,
        // and hard-clip it to the panel. Limit the amount shown to the useful top lines.
        graphics.enableScissor(panelLeft, panelTop, panelRight, panelBottom);
        graphics.pose().pushPose();
        graphics.pose().translate(panelLeft + 2, panelTop + 3, 0);
        graphics.pose().scale(0.75F, 0.75F, 1.0F);
        int y = 0;
        int logicalWidth = 100;
        int maxY = 122;
        for (int i = 0; i < lines.size() && i < 7 && y + mc.font.lineHeight <= maxY; i++) {
            List<net.minecraft.util.FormattedCharSequence> wrapped = mc.font.split(lines.get(i), logicalWidth);
            for (var wrappedLine : wrapped) {
                if (y + mc.font.lineHeight > maxY) break;
                graphics.drawString(mc.font, wrappedLine, 0, y, i == 0 ? 0x322C2A : 0x4B4033, false);
                y += mc.font.lineHeight;
            }
            if (i == 0) y += 2;
        }
        graphics.pose().popPose();
        graphics.disableScissor();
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


    private static void setIntField(Object target, String name, int value) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.setInt(target, value);
                return;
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
