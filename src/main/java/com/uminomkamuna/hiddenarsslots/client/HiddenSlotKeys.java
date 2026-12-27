package com.uminomkamuna.hiddenarsslots.client;

import com.uminomkamuna.hiddenarsslots.HiddenArsSlots;
import net.minecraft.client.KeyMapping;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = HiddenArsSlots.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class HiddenSlotKeys {
    public static KeyMapping NEXT;
    public static KeyMapping PREVIOUS;

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        NEXT = new KeyMapping("key.hiddenarsslots.next", GLFW.GLFW_KEY_RIGHT_BRACKET, "key.categories.hiddenarsslots");
        PREVIOUS = new KeyMapping("key.hiddenarsslots.previous", GLFW.GLFW_KEY_LEFT_BRACKET, "key.categories.hiddenarsslots");
        event.register(NEXT);
        event.register(PREVIOUS);
    }
}
