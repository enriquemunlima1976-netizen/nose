package com.telaranas;

import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Las 10 habilidades del traje. */
public enum Power {
    DISPARO(10), RAFAGA(60), RED(200), TIRON_ENEMIGO(60), LANZAMIENTO(100),
    SUPERSALTO(60), EMBESTIDA(80), ESCUDO(400), SENTIDO(300), PICADA(100);

    public final int cooldown;

    Power(int cooldown) {
        this.cooldown = cooldown;
    }

    public static boolean wearingSuit(Player p) {
        for (var stack : p.getArmorSlots()) {
            if (String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()))
                    .startsWith("powers_heroes_infinity_war:spiderclassic")) return true;
        }
        return false;
    }

    public record Use(int id) {
        static void encode(Use m, FriendlyByteBuf b) { b.writeByte(m.id); }
        static Use decode(FriendlyByteBuf b) { return new Use(b.readByte()); }
        static void handle(Use m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null || !p.isAlive() || p.isSpectator() || !wearingSuit(p)) return;
                if (m.id < 0 || m.id >= values().length) return;
                Power power = values()[m.id];
                long now = p.level().getGameTime();
                String key = "telaranas_cd_" + m.id;
                long ready = p.getPersistentData().getLong(key);
                // margen para la latencia; ignora esperas de otra partida
                if (now + 5 < ready && ready - now <= power.cooldown) return;
                p.getPersistentData().putLong(key, now + power.cooldown);
                power.run(p);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    private void run(ServerPlayer p) {
        long now = p.level().getGameTime();
        p.getPersistentData().putLong("telaranas_seguro", now + 100);
        Vec3 look = p.getLookAngle();
        switch (this) {
            case DISPARO -> shoot(p, 0);
            case RAFAGA -> { for (int i = -2; i <= 2; i++) shoot(p, i * 8); }
            case RED -> {
                for (LivingEntity t : near(p, 8)) {
                    give(t, MobEffects.MOVEMENT_SLOWDOWN, 120, 6);
                    give(t, MobEffects.WEAKNESS, 120, 1);
                    puff(p, t.position().add(0, 1, 0));
                }
            }
            case TIRON_ENEMIGO, LANZAMIENTO -> {
                LivingEntity t = aimed(p);
                if (t == null) return;
                Vec3 way = p.position().subtract(t.position()).normalize();
                if (this == TIRON_ENEMIGO) t.setDeltaMovement(way.scale(1.8).add(0, 0.35, 0));
                else {
                    t.setDeltaMovement(way.x * 0.3, 1.4, way.z * 0.3);
                    t.hurt(p.damageSources().playerAttack(p), 4F);
                }
                t.hurtMarked = true;
                puff(p, t.position().add(0, 1, 0));
            }
            case SUPERSALTO -> push(p, new Vec3(look.x * 0.6, 1.5, look.z * 0.6));
            case EMBESTIDA -> {
                push(p, new Vec3(look.x * 2.2, 0.25, look.z * 2.2));
                for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class,
                        p.getBoundingBox().expandTowards(look.x * 7, 0, look.z * 7).inflate(1),
                        e -> e != p && !e.isAlliedTo(p))) {
                    t.hurt(p.damageSources().playerAttack(p), 8F);
                }
            }
            case ESCUDO -> {
                give(p, MobEffects.DAMAGE_RESISTANCE, 160, 1);
                give(p, MobEffects.ABSORPTION, 160, 1);
            }
            case SENTIDO -> { for (LivingEntity t : near(p, 32)) give(t, MobEffects.GLOWING, 200, 0); }
            case PICADA -> p.getPersistentData().putBoolean("telaranas_picada", true);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1F, 1.3F);
    }

    private static void shoot(ServerPlayer p, float angle) {
        WebShot shot = new WebShot(p.level(), p);
        shot.shootFromRotation(p, p.getXRot(), p.getYRot() + angle, 0F, 2.8F, 0.3F);
        p.level().addFreshEntity(shot);
    }

    private static java.util.List<LivingEntity> near(ServerPlayer p, double radius) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> e != p && e.isAlive() && !e.isAlliedTo(p));
    }

    private static LivingEntity aimed(ServerPlayer p) {
        Vec3 start = p.getEyePosition();
        var block = p.pick(24, 1F, false);
        Vec3 end = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, start, end,
                new AABB(start, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive() && e != p);
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private static void give(LivingEntity t, MobEffect effect, int ticks, int level) {
        t.addEffect(new MobEffectInstance(effect, ticks, level));
    }

    private static void push(ServerPlayer p, Vec3 speed) {
        p.setDeltaMovement(speed);
        p.hurtMarked = true;
    }

    private static void puff(ServerPlayer p, Vec3 at) {
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.ITEM_SNOWBALL, at.x, at.y, at.z, 15, 0.3, 0.5, 0.3, 0.02);
    }
}
