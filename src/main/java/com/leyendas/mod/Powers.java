package com.leyendas.mod;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;

public final class Powers {
    private Powers() {}

    private static final UUID STEP_ID = UUID.fromString("6f1c2b7a-9d34-4c1e-8a55-2b7e0f9c1a11");

    // ---------- Teclas ----------

    public static void use(ServerPlayer p, int slot) {
        switch (HeroData.hero(p)) {
            case CENTELLA -> centella(p, slot);
            case COLOSO -> coloso(p, slot);
            case TEJESOMBRAS -> tejesombras(p, slot);
            case FORJADOR -> forjador(p, slot);
            default -> { }
        }
    }

    private static void centella(ServerPlayer p, int slot) {
        if (slot == 1 && ready(p, "impulso", 60)) {
            Vec3 look = p.getLookAngle();
            push(p, new Vec3(look.x * 2.5, 0.25, look.z * 2.5));
            particles(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 1, 0), 40);
            sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH);
        } else if (slot == 2 && ready(p, "lento", 600)) {
            for (LivingEntity e : nearby(p, 12)) {
                effect(e, MobEffects.MOVEMENT_SLOWDOWN, 120, 4);
                effect(e, MobEffects.WEAKNESS, 120, 1);
                particles(p, ParticleTypes.END_ROD, e.position().add(0, 1, 0), 10);
            }
            sound(p, SoundEvents.BEACON_ACTIVATE);
        } else if (slot == 3) {
            toggle(p, "velocidad");
        }
    }

    private static void coloso(ServerPlayer p, int slot) {
        boolean sun = p.level().isDay() && p.level().canSeeSky(p.blockPosition());
        if (slot == 1 && ready(p, "rayo", sun ? 40 : 120)) {
            beam(p, sun ? 14F : 8F);
        } else if (slot == 2) {
            toggle(p, "vuelo");
        } else if (slot == 3 && ready(p, "golpe", 200)) {
            for (LivingEntity e : nearby(p, 6)) {
                e.hurt(p.damageSources().playerAttack(p), 8F);
                Vec3 away = e.position().subtract(p.position()).normalize();
                e.setDeltaMovement(away.x, 0.8, away.z);
                e.hurtMarked = true;
            }
            particles(p, ParticleTypes.EXPLOSION, p.position(), 8);
            sound(p, SoundEvents.GENERIC_EXPLODE);
        }
    }

    private static void tejesombras(ServerPlayer p, int slot) {
        if (slot == 1) {
            HitResult hit = p.pick(40, 1F, false);
            if (hit.getType() != HitResult.Type.BLOCK) {
                p.displayClientMessage(Component.translatable("msg.leyendas.sin_agarre"), true);
                return;
            }
            if (!ready(p, "gancho", 25)) return;
            Vec3 way = hit.getLocation().subtract(p.position());
            Vec3 speed = way.normalize().scale(Math.min(2.4, 0.6 + way.length() * 0.07));
            push(p, speed.add(0, 0.3, 0));
            line(p, p.getEyePosition(), hit.getLocation(), ParticleTypes.SQUID_INK);
            sound(p, SoundEvents.FISHING_BOBBER_THROW);
        } else if (slot == 2) {
            toggle(p, "sigilo");
        } else if (slot == 3 && ready(p, "salto", 100)) {
            Vec3 look = p.getLookAngle();
            for (double d = 10; d >= 2; d -= 0.5) {
                Vec3 move = look.scale(d);
                if (p.level().noCollision(p, p.getBoundingBox().move(move))) {
                    particles(p, ParticleTypes.LARGE_SMOKE, p.position().add(0, 1, 0), 30);
                    p.teleportTo(p.getX() + move.x, p.getY() + move.y, p.getZ() + move.z);
                    p.resetFallDistance();
                    sound(p, SoundEvents.ENDERMAN_TELEPORT);
                    break;
                }
            }
        }
    }

    private static void forjador(ServerPlayer p, int slot) {
        if (slot == 1 && spend(p, 30)) {
            for (LivingEntity e : nearby(p, 8)) {
                e.hurt(p.damageSources().indirectMagic(p, p), 10F);
                particles(p, ParticleTypes.ELECTRIC_SPARK, e.position().add(0, 1, 0), 20);
            }
            particles(p, ParticleTypes.FLASH, p.position().add(0, 1, 0), 1);
            sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT);
        } else if (slot == 2) {
            if (!HeroData.mode(p) && HeroData.energy(p) < 10) return;
            toggle(p, "propulsores");
        } else if (slot == 3 && spend(p, 40)) {
            effect(p, MobEffects.ABSORPTION, 200, 3);
            effect(p, MobEffects.FIRE_RESISTANCE, 200, 0);
            sound(p, SoundEvents.BEACON_POWER_SELECT);
        }
    }

    // ---------- Poderes pasivos (servidor, cada tick) ----------

    public static void tick(ServerPlayer p) {
        Hero hero = HeroData.hero(p);
        if (hero == Hero.NINGUNO) return;
        boolean mode = HeroData.mode(p);
        boolean refresh = p.tickCount % 10 == 0;

        setFlight(p, mode && (hero == Hero.COLOSO || hero == Hero.FORJADOR));
        setStep(p, hero == Hero.CENTELLA && mode);

        switch (hero) {
            case CENTELLA -> {
                if (refresh && mode) {
                    effect(p, MobEffects.MOVEMENT_SPEED, 30, 4);
                    effect(p, MobEffects.DIG_SPEED, 30, 1);
                }
            }
            case COLOSO -> {
                if (refresh) {
                    effect(p, MobEffects.DAMAGE_BOOST, 30, 2);
                    effect(p, MobEffects.DAMAGE_RESISTANCE, 30, 1);
                }
            }
            case TEJESOMBRAS -> {
                if (refresh) {
                    effect(p, MobEffects.JUMP, 30, 1);
                    if (mode && p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7) {
                        effect(p, MobEffects.INVISIBILITY, 30, 0);
                        for (LivingEntity e : nearby(p, 16)) {
                            if (e instanceof Mob mob && mob.getTarget() == p) mob.setTarget(null);
                        }
                    }
                }
            }
            case FORJADOR -> {
                if (refresh) effect(p, MobEffects.DAMAGE_RESISTANCE, 30, 1);
                if (p.tickCount % 20 == 0) {
                    boolean flying = p.getAbilities().flying;
                    HeroData.setEnergy(p, HeroData.energy(p) + (flying ? -4 : 3));
                    if (HeroData.energy(p) == 0 && mode) HeroData.setMode(p, false);
                    if (HeroData.energy(p) < 100) {
                        p.displayClientMessage(Component.translatable("msg.leyendas.energia", HeroData.energy(p)), true);
                    }
                }
                if (p.getAbilities().flying) particles(p, ParticleTypes.FLAME, p.position(), 2);
            }
            default -> { }
        }
    }

    /** Quita todo lo que dio el heroe anterior. */
    public static void clear(ServerPlayer p) {
        setFlight(p, false);
        setStep(p, false);
    }

    // ---------- Ayudas ----------

    private static void setFlight(ServerPlayer p, boolean allow) {
        if (p.isCreative() || p.isSpectator()) return;
        boolean granted = HeroData.tag(p).getBoolean("leyendas_vuelo");
        if (allow && !p.getAbilities().mayfly) {
            p.getAbilities().mayfly = true;
            HeroData.tag(p).putBoolean("leyendas_vuelo", true);
            p.onUpdateAbilities();
        } else if (!allow && granted) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            HeroData.tag(p).putBoolean("leyendas_vuelo", false);
            p.onUpdateAbilities();
        }
    }

    private static void setStep(ServerPlayer p, boolean on) {
        AttributeInstance step = p.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get());
        if (step == null) return;
        boolean has = step.getModifier(STEP_ID) != null;
        if (on && !has) {
            step.addTransientModifier(new AttributeModifier(STEP_ID, "leyendas_paso", 0.5, AttributeModifier.Operation.ADDITION));
        } else if (!on && has) {
            step.removeModifier(STEP_ID);
        }
    }

    private static void toggle(ServerPlayer p, String name) {
        boolean on = !HeroData.mode(p);
        HeroData.setMode(p, on);
        p.displayClientMessage(Component.translatable("msg.leyendas." + name + (on ? ".on" : ".off")), true);
    }

    private static boolean ready(ServerPlayer p, String key, int ticks) {
        long left = HeroData.useCooldown(p, key, ticks);
        if (left > 0) p.displayClientMessage(Component.translatable("msg.leyendas.recarga", (left + 19) / 20), true);
        return left == 0;
    }

    private static boolean spend(ServerPlayer p, int cost) {
        int energy = HeroData.energy(p);
        if (energy < cost) {
            p.displayClientMessage(Component.translatable("msg.leyendas.energia", energy), true);
            return false;
        }
        HeroData.setEnergy(p, energy - cost);
        return true;
    }

    private static void beam(ServerPlayer p, float damage) {
        Vec3 start = p.getEyePosition();
        HitResult block = p.pick(32, 1F, false);
        Vec3 end = block.getType() == HitResult.Type.MISS
                ? start.add(p.getLookAngle().scale(32)) : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, start, end,
                new AABB(start, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive() && e != p);
        if (hit != null) {
            Entity target = hit.getEntity();
            target.hurt(p.damageSources().indirectMagic(p, p), damage);
            target.setSecondsOnFire(4);
            end = target.getBoundingBox().getCenter();
        }
        line(p, start.add(0, -0.2, 0), end, ParticleTypes.FLAME);
        sound(p, SoundEvents.BLAZE_SHOOT);
    }

    private static List<LivingEntity> nearby(ServerPlayer p, double radius) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> e != p && e.isAlive() && !e.isAlliedTo(p));
    }

    private static void effect(LivingEntity e, MobEffect effect, int ticks, int level) {
        e.addEffect(new MobEffectInstance(effect, ticks, level, true, false, true));
    }

    private static void push(ServerPlayer p, Vec3 speed) {
        p.setDeltaMovement(speed);
        p.hurtMarked = true;
        p.resetFallDistance();
    }

    private static void particles(ServerPlayer p, ParticleOptions type, Vec3 at, int count) {
        ((ServerLevel) p.level()).sendParticles(type, at.x, at.y, at.z, count, 0.3, 0.3, 0.3, 0.02);
    }

    private static void line(ServerPlayer p, Vec3 from, Vec3 to, ParticleOptions type) {
        Vec3 way = to.subtract(from);
        int steps = (int) (way.length() * 3);
        for (int i = 2; i < steps; i++) {
            Vec3 at = from.add(way.scale((double) i / steps));
            ((ServerLevel) p.level()).sendParticles(type, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    private static void sound(ServerPlayer p, SoundEvent sound) {
        BlockPos pos = p.blockPosition();
        p.level().playSound(null, pos, sound, SoundSource.PLAYERS, 1F, 1F);
    }
}
