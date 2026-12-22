package com.telaranas;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;

/** Supervelocidad que se enciende y se apaga. */
public final class Speed {
    private Speed() {}

    private static final int LEVEL = 14;
    private static final String KEY = "telaranas_velocidad";
    private static final UUID STEP = UUID.fromString("b3a1f0c2-6d4e-4b7a-9c21-5e8f1a2d3c44");

    /** Sirve en cliente y servidor: el efecto se sincroniza solo. */
    public static boolean running(Player p) {
        MobEffectInstance effect = p.getEffect(MobEffects.MOVEMENT_SPEED);
        return effect != null && effect.getAmplifier() >= LEVEL;
    }

    public static boolean active(Player p) {
        return p.getPersistentData().getBoolean(KEY);
    }

    public static void toggle(ServerPlayer p) {
        if (active(p)) {
            stop(p);
        } else if (p.isCreative() || Energy.get(p) >= 10) {
            p.getPersistentData().putBoolean(KEY, true);
            p.displayClientMessage(Component.translatable("msg.telaranas.velocidad_on"), true);
        }
    }

    private static void stop(ServerPlayer p) {
        p.getPersistentData().putBoolean(KEY, false);
        p.removeEffect(MobEffects.MOVEMENT_SPEED);
        p.displayClientMessage(Component.translatable("msg.telaranas.velocidad_off"), true);
    }

    public static void tick(ServerPlayer p) {
        boolean on = active(p);
        var step = p.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get());
        if (step != null) {
            if (on && step.getModifier(STEP) == null) {
                step.addTransientModifier(new AttributeModifier(STEP, "telaranas_paso", 0.6, AttributeModifier.Operation.ADDITION));
            } else if (!on && step.getModifier(STEP) != null) {
                step.removeModifier(STEP);
            }
        }
        if (!on) return;
        // gasta 2 puntos por segundo
        if (!p.isCreative() && p.tickCount % 10 == 0) Energy.set(p, Energy.get(p) - 1);
        if (Power.kitOf(p) != Power.Kit.FLASH || (!p.isCreative() && Energy.get(p) == 0)) {
            stop(p);
            return;
        }
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 10, LEVEL, true, false, true));
    }
}
