package com.telaranas;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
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

    private static final KeyMapping NEXT = key("cambiar3", GLFW.GLFW_KEY_X);
    private static final KeyMapping USE = key("usar2", GLFW.GLFW_KEY_Z);
    private static final KeyMapping SPEED = key("velocidad", GLFW.GLFW_KEY_H);
    private static final KeyMapping LOW = key("ahorro", GLFW.GLFW_KEY_K);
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
            e.register(LOW);
            e.register(SPEED);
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
        if (p == null) return;
        while (LOW.consumeClick()) {
            Low.toggle();
            p.displayClientMessage(Component.translatable(Low.on ? "msg.telaranas.ahorro_on" : "msg.telaranas.ahorro_off"), true);
        }
        if (Power.kitOf(p) == null) return;
        java.util.List<Power> list = Power.of(Power.kitOf(p));
        int total = list.size();
        selected %= total;
        while (SPEED.consumeClick()) {
            if (Power.kitOf(p) == Power.Kit.FLASH) Telaranas.CHANNEL.sendToServer(new Power.Use(Power.VELOCIDAD.ordinal()));
        }
        while (NEXT.consumeClick()) next(p, total);
        while (USE.consumeClick()) {
            Power power = list.get(selected);
            if (power.needsCartridge() && !Power.hasCartridge(p)) {
                p.displayClientMessage(Component.translatable("msg.telaranas.sin_cartucho"), true);
                continue;
            }
            if (!p.isCreative() && Energy.client < power.cost() && !(power == Power.VELOCIDAD && Speed.running(p))) continue;
            if (left(p, power.ordinal()) > 0 || (power == Power.PICADA && p.onGround())) continue;
            READY[power.ordinal()] = p.level().getGameTime() + power.cooldown;
            Telaranas.CHANNEL.sendToServer(new Power.Use(power.ordinal()));
            Swing.animate(p, power);
        }
    }

    private static void next(LocalPlayer p, int total) {
        selected = (selected + (p.isShiftKeyDown() ? total - 1 : 1)) % total;
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || mc.options.renderDebug || Power.kitOf(p) == null) return;
        java.util.List<Power> list = Power.of(Power.kitOf(p));
        GuiGraphics g = e.getGuiGraphics();
        int panel = 138;
        int x = g.guiWidth() - panel - 4;
        int y = g.guiHeight() / 2 - (list.size() * 14 + 16) / 2;

        // barra de energia
        g.fill(x, y, x + panel, y + 13, 0xB0101018);
        g.fill(x + 2, y + 2, x + 2 + (panel - 4) * Energy.client / Energy.MAX, y + 11, 0xFF2FA8E0);
        g.drawCenteredString(mc.font, I18n.get("hud.telaranas.energia", Energy.client), x + panel / 2, y + 3, 0xFFFFFF);
        y += 16;

        for (Power power : list) {
            // en ahorro solo se dibuja la habilidad elegida
            if (Low.on && list.indexOf(power) != selected % list.size()) continue;
            long left = left(p, power.ordinal());
            boolean marked = list.indexOf(power) == selected % list.size();
            boolean noEnergy = !p.isCreative() && Energy.client < power.cost();
            g.fill(x, y, x + panel, y + 13, marked ? 0xC0802020 : 0x80101018);
            if (marked) g.fill(x - 3, y, x - 1, y + 13, 0xFFFFD040);
            // barra de recarga: se llena hasta que la habilidad esta lista
            int ready = (int) ((panel) * (power.cooldown - left) / power.cooldown);
            g.fill(x, y + 11, x + ready, y + 13, left > 0 ? 0xFF808080 : 0xFF50D060);
            String name = I18n.get("power.telaranas." + power.name().toLowerCase(java.util.Locale.ROOT));
            int color = left > 0 || noEnergy ? 0x888888 : 0xFFFFFF;
            g.drawString(mc.font, name, x + 4, y + 2, color);
            String info = left > 0 ? (left + 19) / 20 + "s" : String.valueOf(power.cost());
            if (power == Power.VELOCIDAD) info = Speed.running(p) ? "ON" : "OFF";
            g.drawString(mc.font, info, x + panel - 4 - mc.font.width(info), y + 2, noEnergy ? 0xFF6060 : 0x80C8FF);
            y += 14;
        }
    }
}
