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

/** Habilidades de cada equipo. */
public enum Power {
    DISPARO(10), RAFAGA(60), RED(200), TIRON_ENEMIGO(60), LANZAMIENTO(100),
    SUPERSALTO(60), EMBESTIDA(80), ESCUDO(400), PICADA(100),
    VELOCIDAD(Kit.FLASH, 10), IMPULSO(Kit.FLASH, 40), LENTO(Kit.FLASH, 400), TORBELLINO(Kit.FLASH, 200), DESCARGA(Kit.FLASH, 80),
    BLOQUEO(Kit.ESCUDO, 160), CARGA(Kit.ESCUDO, 80), GOLPE_SUELO(Kit.ESCUDO, 160),
    ONDA(Kit.GUANTE, 100), LEVITAR(Kit.GUANTE, 200), AGARRE(Kit.GUANTE, 60), CHASQUIDO(Kit.GUANTE, 6000);

    public enum Kit { ARANA, FLASH, ESCUDO, GUANTE }

    public final Kit kit;
    public final int cooldown;

    Power(int cooldown) {
        this(Kit.ARANA, cooldown);
    }

    Power(Kit kit, int cooldown) {
        this.kit = kit;
        this.cooldown = cooldown;
    }

    /** El objeto en la mano manda sobre el traje puesto. null = ninguno. */
    public static Kit kitOf(Player p) {
        if (p.getMainHandItem().is(HeroItems.GLOVE.get()) || p.getOffhandItem().is(HeroItems.GLOVE.get())) return Kit.GUANTE;
        if (is(p.getMainHandItem(), "powers_heroes_ultimate:escudocapitanamerica") || is(p.getOffhandItem(), "powers_heroes_ultimate:escudocapitanamerica")) return Kit.ESCUDO;
        for (var stack : p.getArmorSlots()) {
            if (String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())).startsWith("powers_heroes_ultimate:flash_")) return Kit.FLASH;
        }
        return wearingSuit(p) ? Kit.ARANA : null;
    }

    public boolean needsCartridge() {
        return this == DISPARO || this == RAFAGA;
    }

    public static boolean hasCartridge(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (is(p.getInventory().getItem(i), "powers_heroes_ultimate:lanzatelara")) return true;
        }
        return false;
    }

    private static boolean is(net.minecraft.world.item.ItemStack stack, String id) {
        return id.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())));
    }

    private static final java.util.Map<Kit, java.util.List<Power>> LISTS = new java.util.EnumMap<>(Kit.class);

    public static java.util.List<Power> of(Kit kit) {
        return LISTS.computeIfAbsent(kit, k -> java.util.Arrays.stream(values()).filter(x -> x.kit == k).toList());
    }

    public int cost() {
        return this == CHASQUIDO ? Energy.MAX : Math.min(60, 8 + cooldown / 8);
    }

    public static boolean wearingSuit(Player p) {
        for (var stack : p.getArmorSlots()) {
            if (String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()))
                    .startsWith("powers_heroes_ultimate:spiderclassic")) return true;
        }
        return false;
    }

    public record Use(int id) {
        static void encode(Use m, FriendlyByteBuf b) { b.writeByte(m.id); }
        static Use decode(FriendlyByteBuf b) { return new Use(b.readByte()); }
        static void handle(Use m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null || !p.isAlive() || p.isSpectator()) return;
                if (m.id < 0 || m.id >= values().length) return;
                Power power = values()[m.id];
                if (power.kit != kitOf(p)) return;
                if (power.needsCartridge() && !hasCartridge(p)) return;
                long now = p.level().getGameTime();
                String key = "telaranas_cd_" + m.id;
                long ready = p.getPersistentData().getLong(key);
                // margen para la latencia; ignora esperas de otra partida
                if (now + 5 < ready && ready - now <= power.cooldown) return;
                if (power == VELOCIDAD) {
                    p.getPersistentData().putLong(key, now + power.cooldown);
                    Speed.toggle(p);
                    return;
                }
                if (!p.isCreative()) {
                    if (Energy.get(p) < power.cost()) return;
                    Energy.set(p, Energy.get(p) - power.cost());
                }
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
                if (aimed(p) instanceof net.minecraft.world.entity.Mob mob && mob.getMaxHealth() < 100) {
                    Vec3 from = p.getEyePosition().add(0, -0.3, 0);
                    Vec3 way = mob.getEyePosition().subtract(from);
                    for (int i = 1; i < 30; i++) {
                        Vec3 at = from.add(way.scale(i / 30.0));
                        ((ServerLevel) p.level()).sendParticles(ParticleTypes.ITEM_SNOWBALL, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                    }
                    Trap.catchMob((ServerLevel) p.level(), mob, p.position());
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
            case PICADA -> p.getPersistentData().putBoolean("telaranas_picada", true);
            case VELOCIDAD -> { }   // se maneja en Speed
            case IMPULSO -> push(p, new Vec3(look.x * 3, 0.2, look.z * 3));
            case LENTO -> { for (LivingEntity t : near(p, 12)) give(t, MobEffects.MOVEMENT_SLOWDOWN, 120, 5); }
            case TORBELLINO -> blast(p, 6, 5F, 0.9);
            case DESCARGA -> {
                LivingEntity t = aimed(p);
                if (t == null) return;
                t.hurt(p.damageSources().indirectMagic(p, p), 10F);
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + 1, t.getZ(), 40, 0.4, 0.6, 0.4, 0.2);
            }
            case BLOQUEO -> give(p, MobEffects.DAMAGE_RESISTANCE, 60, 3);
            case CARGA -> {
                push(p, new Vec3(look.x * 1.8, 0.25, look.z * 1.8));
                give(p, MobEffects.DAMAGE_RESISTANCE, 40, 2);
                for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class,
                        p.getBoundingBox().expandTowards(look.x * 6, 0, look.z * 6).inflate(1),
                        e -> e != p && !e.isAlliedTo(p))) {
                    t.hurt(p.damageSources().playerAttack(p), 9F);
                    t.knockback(1.6, -look.x, -look.z);
                }
            }
            case GOLPE_SUELO -> blast(p, 5, 8F, 0.8);
            case ONDA -> blast(p, 10, 12F, 1.6);
            case LEVITAR -> { for (LivingEntity t : near(p, 10)) give(t, MobEffects.LEVITATION, 60, 1); }
            case AGARRE -> {
                LivingEntity t = aimed(p);
                if (t == null) return;
                t.setDeltaMovement(p.position().subtract(t.position()).normalize().scale(1.8).add(0, 0.35, 0));
                t.hurtMarked = true;
            }
            case CHASQUIDO -> {
                // hasta 5 enemigos; no afecta a jugadores ni a jefes
                near(p, 24).stream()
                        .filter(t -> t instanceof net.minecraft.world.entity.monster.Enemy && t.getMaxHealth() < 100)
                        .limit(5).forEach(t -> {
                            ((ServerLevel) p.level()).sendParticles(ParticleTypes.ASH, t.getX(), t.getY() + 1, t.getZ(), 80, 0.3, 0.7, 0.3, 0.02);
                            t.hurt(p.damageSources().indirectMagic(p, p), 1000F);
                        });
            }
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1F, 1.3F);
    }

    private static void blast(ServerPlayer p, double radius, float damage, double force) {
        for (LivingEntity t : near(p, radius)) {
            t.hurt(p.damageSources().playerAttack(p), damage);
            t.knockback(force, p.getX() - t.getX(), p.getZ() - t.getZ());
        }
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.5, p.getZ(), 12, radius / 3, 0.2, radius / 3, 0);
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
