package com.telaranas;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;

/** Telarana que pega a una criatura a la pared durante 10 segundos. */
public final class Trap {
    private Trap() {}

    private static final String UNTIL = "telaranas_atrapado";

    static void catchMob(ServerLevel level, Mob mob, Vec3 from) {
        Vec3 center = mob.position().add(0, mob.getBbHeight() / 2, 0);
        Vec3 way = new Vec3(center.x - from.x, 0, center.z - from.z).normalize();
        HitResult wall = level.clip(new ClipContext(center, center.add(way.scale(8)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        var data = mob.getPersistentData();
        if (!data.contains(UNTIL)) {
            data.putBoolean("telaranas_ia", mob.isNoAi());
            data.putBoolean("telaranas_gravedad", mob.isNoGravity());
        }
        data.putLong(UNTIL, level.getGameTime() + 200);
        if (wall.getType() == HitResult.Type.BLOCK) {
            Vec3 at = wall.getLocation().subtract(way.scale(mob.getBbWidth() / 2 + 0.1));
            double y = mob.getY() + 0.6;
            if (level.noCollision(mob, mob.getBoundingBox().move(at.x - mob.getX(), y - mob.getY(), at.z - mob.getZ()))) {
                mob.teleportTo(at.x, y, at.z);
            }
        }
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setNoAi(true);
        mob.setNoGravity(true);
    }

    static void tick(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        var data = mob.getPersistentData();
        if (!data.contains(UNTIL)) return;
        if (level.getGameTime() >= data.getLong(UNTIL)) {
            mob.setNoAi(data.getBoolean("telaranas_ia"));
            mob.setNoGravity(data.getBoolean("telaranas_gravedad"));
            data.remove(UNTIL);
        } else if (mob.tickCount % 5 == 0) {
            level.sendParticles(ParticleTypes.ITEM_SNOWBALL, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(),
                    6, mob.getBbWidth() / 2, mob.getBbHeight() / 3, mob.getBbWidth() / 2, 0);
        }
    }
}
