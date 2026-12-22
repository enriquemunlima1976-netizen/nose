package com.telaranas;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Lista de habilidades a la derecha, cambio y uso. */
@Mod.EventBusSubscriber(modid = Telaranas.MODID, value = Dist.CLIENT)
public final class Hud {
    private Hud() {}

    private static final KeyMapping NEXT = key("cambiar", GLFW.GLFW_KEY_N);
    private static final KeyMapping USE = key("usar", GLFW.GLFW_KEY_M);
    private static final long[] READY = new long[Power.values().length];
    private static int selected;

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.telaranas." + name, InputConstants.Type.KEYSYM, code, "key.categories.telaranas");
    }

    @Mod.EventBusSubscriber(modid = Telaranas.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(NEXT);
            e.register(USE);
        }
    }

    private static long left(LocalPlayer p, int i) {
        long left = READY[i] - p.level().getGameTime();
        return left > Power.values()[i].cooldown ? 0 : Math.max(0, left);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || Power.kitOf(p) == null) return;
        java.util.List<Power> list = Power.of(Power.kitOf(p));
        int total = list.size();
        selected %= total;
        while (NEXT.consumeClick()) selected = (selected + (p.isShiftKeyDown() ? total - 1 : 1)) % total;
        while (USE.consumeClick()) {
            Power power = list.get(selected);
            if (left(p, power.ordinal()) > 0 || (power == Power.PICADA && p.onGround())) continue;
            READY[power.ordinal()] = p.level().getGameTime() + power.cooldown;
            Telaranas.CHANNEL.sendToServer(new Power.Use(power.ordinal()));
            Swing.animate(p, power);
        }
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || mc.options.renderDebug || Power.kitOf(p) == null) return;
        java.util.List<Power> list = Power.of(Power.kitOf(p));
        GuiGraphics g = e.getGuiGraphics();
        int width = g.guiWidth();
        int y = g.guiHeight() / 2 - list.size() * 6;
        for (Power power : list) {
            int i = power.ordinal();
            String text = I18n.get("power.telaranas." + power.name().toLowerCase(java.util.Locale.ROOT));
            long left = left(p, i);
            if (left > 0) text += " " + (left + 19) / 20 + "s";
            int x = width - mc.font.width(text) - 6;
            g.fill(x - 3, y - 2, width - 2, y + 10, list.indexOf(power) == selected % list.size() ? 0xC0B02020 : 0x70000000);
            g.drawString(mc.font, text, x, y, left > 0 ? 0x888888 : 0xFFFFFF);
            y += 12;
        }
    }
}
