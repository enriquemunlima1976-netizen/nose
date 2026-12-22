package com.leyendas.mod.client;

import com.leyendas.mod.LeyendasMod;
import com.leyendas.mod.Network;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public final class Keys {
    private Keys() {}

    private static final KeyMapping[] POWERS = {
            key("poder1", GLFW.GLFW_KEY_R), key("poder2", GLFW.GLFW_KEY_G), key("poder3", GLFW.GLFW_KEY_V)
    };

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.leyendas." + name, InputConstants.Type.KEYSYM, code, "key.categories.leyendas");
    }

    @Mod.EventBusSubscriber(modid = LeyendasMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void onRegister(RegisterKeyMappingsEvent event) {
            for (KeyMapping k : POWERS) event.register(k);
        }
    }

    @Mod.EventBusSubscriber(modid = LeyendasMod.MODID, value = Dist.CLIENT)
    public static final class Press {
        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            for (int i = 0; i < POWERS.length; i++) {
                while (POWERS[i].consumeClick()) Network.CHANNEL.sendToServer(new Network.UsePower(i + 1));
            }
        }
    }
}
