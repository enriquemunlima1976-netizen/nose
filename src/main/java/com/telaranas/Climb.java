package com.telaranas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.math.Axis;

/** Partes pasivas del traje: trepar paredes y techos, y aviso de peligro. */
@Mod.EventBusSubscriber(modid = Telaranas.MODID, value = Dist.CLIENT)
public final class Climb {
    private Climb() {}

    private static Direction wall;       // pared a la que esta agarrado
    private static boolean ceiling;
    private static String animation;
    private static int jumpWait;
    private static Entity threat;
    private static float bodyYaw;
    private static float[] saved;

    public static boolean attached() {
        return wall != null || ceiling;
    }

    private static boolean touches(LocalPlayer p, double x, double y, double z) {
        return !p.level().noCollision(p, p.getBoundingBox().move(x, y, z));
    }

    private static boolean touches(LocalPlayer p, Direction d) {
        return touches(p, d.getStepX() * 0.15, 0.05, d.getStepZ() * 0.15);
    }

    private static void show(LocalPlayer p, String name) {
        if (java.util.Objects.equals(name, animation)) return;
        animation = name;
        Anim.play(p, name);
    }

    private static void letGo(LocalPlayer p) {
        wall = null;
        ceiling = false;
        show(p, null);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) { wall = null; ceiling = false; animation = null; threat = null; return; }
        if (mc.isPaused()) return;
        boolean suit = Power.wearingSuit(p);
        if (p.tickCount % 5 == 0) threat = suit ? findThreat(p) : null;
        if (jumpWait > 0) jumpWait--;
        if (!suit || p.isInWater() || p.getAbilities().flying || p.isPassenger()) {
            if (attached()) letGo(p);
            return;
        }

        boolean up = mc.options.keyUp.isDown(), down = mc.options.keyDown.isDown();
        boolean left = mc.options.keyLeft.isDown(), right = mc.options.keyRight.isDown();
        boolean jump = mc.options.keyJump.isDown();
        double yaw = Math.toRadians(p.getYRot());
        Vec3 look = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));

        // techo: se agarra al tocarlo saltando o trepando; Shift para soltarse
        boolean roof = touches(p, 0, 0.2, 0);
        if (roof && !p.onGround() && (jump || wall != null)) ceiling = true;
        if (ceiling) {
            if (!roof || mc.options.keyShift.isDown()) { letGo(p); return; }
            wall = null;
            Vec3 move = Vec3.ZERO;
            if (up) move = move.add(look);
            if (down) move = move.subtract(look);
            if (right) move = move.add(side);
            if (left) move = move.subtract(side);
            boolean moving = move.lengthSqr() > 0;
            move = moving ? move.normalize().scale(0.16) : Vec3.ZERO;
            p.setDeltaMovement(move.x, 0.1, move.z);
            p.resetFallDistance();
            show(p, moving ? "techo" : "techo_quieto");
            return;
        }

        if (wall == null) {
            if (jumpWait == 0 && p.horizontalCollision && up) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    if (touches(p, d)) { wall = d; break; }
                }
            }
            if (wall == null) return;
        }
        if (!touches(p, wall)) {        // llego arriba o se acabo la pared
            if (up) p.setDeltaMovement(wall.getStepX() * 0.25, 0.35, wall.getStepZ() * 0.25);
            letGo(p);
            return;
        }
        if (jump && jumpWait == 0) {    // salta alejandose de la pared
            p.setDeltaMovement(-wall.getStepX() * 0.5, 0.45, -wall.getStepZ() * 0.5);
            jumpWait = 10;
            letGo(p);
            return;
        }
        if (p.onGround() && down) { letGo(p); return; }

        Vec3 tangent = new Vec3(-wall.getStepZ(), 0, wall.getStepX());
        if (tangent.dot(side) < 0) tangent = tangent.scale(-1);
        double across = (right ? 0.14 : 0) - (left ? 0.14 : 0);
        double rise = up ? 0.2 : down ? -0.2 : 0;
        p.setDeltaMovement(tangent.x * across + wall.getStepX() * 0.05, rise, tangent.z * across + wall.getStepZ() * 0.05);
        p.resetFallDistance();
        boolean moving = rise != 0 || across != 0;
        float turn = Mth.wrapDegrees(p.getYRot() - wall.toYRot());
        if (Math.abs(turn) < 60) {            // mirando la pared
            bodyYaw = wall.toYRot();
            show(p, moving ? "trepar" : "trepar_quieto");
        } else if (Math.abs(turn) > 130) {    // de espaldas a la pared
            bodyYaw = wall.toYRot() + 180;
            show(p, "pared_atras");
        } else {                              // de lado: se sujeta con ese brazo
            bodyYaw = wall.toYRot() + (turn > 0 ? 90 : -90);
            show(p, turn > 0 ? "pared_izq" : "pared_der");
        }
    }

    /** Gira el cuerpo solo al dibujarlo; la cabeza sigue la mirada. */
    @SubscribeEvent
    public static void before(RenderPlayerEvent.Pre e) {
        var p = e.getEntity();
        if (p != Minecraft.getInstance().player || wall == null) return;
        saved = new float[] {p.yBodyRot, p.yBodyRotO, p.yHeadRot, p.yHeadRotO};
        float head = bodyYaw + Mth.clamp(Mth.wrapDegrees(p.getYRot() - bodyYaw), -70F, 70F);
        p.yBodyRot = bodyYaw;
        p.yBodyRotO = bodyYaw;
        p.yHeadRot = head;
        p.yHeadRotO = head;
    }

    @SubscribeEvent
    public static void after(RenderPlayerEvent.Post e) {
        var p = e.getEntity();
        if (p != Minecraft.getInstance().player || saved == null) return;
        p.yBodyRot = saved[0];
        p.yBodyRotO = saved[1];
        p.yHeadRot = saved[2];
        p.yHeadRotO = saved[3];
        saved = null;
    }

    /** Enemigo cercano o proyectil que viene hacia el jugador. */
    private static Entity findThreat(LocalPlayer p) {
        Entity best = null;
        for (Entity t : p.level().getEntities(p, p.getBoundingBox().inflate(14))) {
            boolean danger = t instanceof Enemy && t.distanceToSqr(p) < 100;
            if (t instanceof Projectile shot && shot.getOwner() != p && shot.getDeltaMovement().lengthSqr() > 0.1) {
                danger = shot.getDeltaMovement().dot(p.position().subtract(shot.position())) > 0;
            }
            if (danger && (best == null || t.distanceToSqr(p) < best.distanceToSqr(p))) best = t;
        }
        return best;
    }

    /** Aviso propio: flechas naranjas que apuntan hacia el peligro. */
    @SubscribeEvent
    public static void warning(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || threat == null || !threat.isAlive() || mc.options.hideGui) return;
        Vec3 to = threat.position().subtract(p.position());
        float angle = (float) Math.toDegrees(Math.atan2(-to.x, to.z)) - p.getYRot();
        GuiGraphics g = e.getGuiGraphics();
        int color = (p.tickCount / 4 % 2 == 0) ? 0xFFFF8C1A : 0xFFFFB347;
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2F, g.guiHeight() / 2F, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        for (int layer = 0; layer < 3; layer++) {
            int radius = 34 + layer * 7, half = 4 + layer * 3;
            for (int x = -half; x <= half; x++) {
                int y = -radius + Math.abs(x) / 2;
                g.fill(x, y, x + 1, y + 2, color);
            }
        }
        g.pose().popPose();
    }
}
