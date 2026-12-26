package com.telaranas;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.tags.FluidTags;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/** Fisica y animaciones: todo en el cliente, donde se calcula el movimiento. */
@Mod.EventBusSubscriber(modid = Telaranas.MODID, value = Dist.CLIENT)
public final class Swing {
    private Swing() {}

    private static final KeyMapping MODE = key("modo", GLFW.GLFW_KEY_B);
    private static final KeyMapping ZIP = key("tiron2", GLFW.GLFW_KEY_C);
    private static final KeyMapping DIVE = key("picada2", GLFW.GLFW_KEY_N);

    private static Vec3 anchor;
    private static double rope;
    private static int flip;       // ticks que quedan de voltereta
    private static int cooldown;
    private static boolean diving;
    private static boolean needRelease;
    private static float tilt, roll;
    private static final KeyMapping BOOST = key("propulsion", GLFW.GLFW_KEY_Y);
    private static boolean airborne;       // despues de usar la telarana
    private static double fallSpeed;
    private static int landing, cinematic, boostWait;
    private static CameraType savedCamera;
    private static boolean hanging;
    private static boolean twoHands;
    private static double peak;
    private static final int THROW = 10;
    private static int throwTicks;
    private static int shake;

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.telaranas." + name, InputConstants.Type.KEYSYM, code, "key.categories.telaranas");
    }

    @Mod.EventBusSubscriber(modid = Telaranas.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(MODE);
            e.register(ZIP);
            e.register(DIVE);
            e.register(BOOST);
        }
    }

    private static void send(int id) {
        Telaranas.CHANNEL.sendToServer(new Telaranas.Action(id));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) { anchor = null; airborne = false; hanging = false; restoreCamera(mc); return; }
        if (mc.isPaused()) return;
        if (boostWait > 0) boostWait--;
        if (throwTicks > 0) throwTicks--;
        if (shake > 0) shake--;
        if (cinematic > 0 && --cinematic == 0) restoreCamera(mc);
        if (landing > 0) {
            landing--;
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        }
        // altura maxima alcanzada en el aire
        if (p.isInWater() || p.getAbilities().flying || p.isFallFlying() || anchor != null || Climb.attached()) {
            peak = p.getY();
        } else if (!p.onGround()) {
            peak = Math.max(peak, p.getY());
        } else {
            if (peak - p.getY() >= 8 && Power.kitOf(p) != null) {
                boolean suit = Power.kitOf(p) == Power.Kit.ARANA;
                landing = 34;
                Anim.play(p, suit ? "caida_traje" : "aterrizaje");
                film(mc, 38);
                shake = 10;
                dust(p);
            }
            peak = p.getY();
            airborne = false;
        }
        fallSpeed = p.getDeltaMovement().y;
        boolean boost = false;
        while (BOOST.consumeClick()) boost = true;
        if (boost && anchor != null && boostWait == 0) {
            p.setDeltaMovement(p.getDeltaMovement().add(p.getLookAngle().scale(1.1)).add(0, 0.25, 0));
            boostWait = 20;
            send(Telaranas.ZIP);
        }
        if (hanging && anchor == null) {
            hanging = false;
            if (flip == 0) Anim.play(p, null);
        }
        if (cooldown > 0) cooldown--;
        if (flip > 0) flip--;
        if (p.onGround()) diving = false;

        while (MODE.consumeClick()) { anchor = null; send(Telaranas.TOGGLE); }
        boolean holding = Telaranas.holding(p);
        while (ZIP.consumeClick()) if (holding && cooldown == 0) zip(p);
        while (DIVE.consumeClick()) {
            if (holding && !p.onGround()) {
                anchor = null;
                diving = true;
                airborne = true;
                Vec3 look = p.getLookAngle();
                p.setDeltaMovement(look.x * 1.2, -2.2, look.z * 1.2);
                send(Telaranas.DIVE);
            }
        }

        if (Speed.running(p) && !p.isShiftKeyDown() && !p.isUnderWater()) {
            BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.1, p.getZ());
            Vec3 m = p.getDeltaMovement();
            if (p.level().getFluidState(below).is(FluidTags.WATER) && m.y <= 0) {
                p.setDeltaMovement(m.x, p.isInWater() ? 0.1 : 0, m.z);
                p.setOnGround(true);
            }
        }

        if (!mc.options.keyUse.isDown()) needRelease = false;
        boolean shooter = Telaranas.isShooter(p.getMainHandItem()) || Telaranas.isShooter(p.getOffhandItem());
        boolean wants = !Climb.attached() && shooter && Telaranas.clientSwingMode && mc.options.keyUse.isDown() && mc.screen == null;
        if (!wants || p.isInWater() || p.getAbilities().flying) {
            if (anchor != null) release(p, false);
        } else if (anchor == null && !needRelease) {
            needRelease = true;
            attach(p);
        }
        if (anchor != null) physics(mc, p);

        // suaviza la inclinacion del cuerpo y de la camara
        Vec3 v = p.getDeltaMovement();
        double side = -v.x * Math.cos(Math.toRadians(p.getYRot())) - v.z * Math.sin(Math.toRadians(p.getYRot()));
        float wantTilt = anchor != null ? (float) Math.min(60, v.horizontalDistance() * 45) : diving ? 140F : 0F;
        float wantRoll = anchor != null ? (float) Math.max(-12, Math.min(12, side * 14)) : 0F;
        tilt += (wantTilt - tilt) * 0.25F;
        roll += (wantRoll - roll) * 0.2F;
    }

    private static Vec3 target(LocalPlayer p) {
        HitResult hit = p.pick(48, 1F, false);
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : null;
    }

    /** Donde apuntas; si no hay nada, busca un poco mas arriba. */
    private static Vec3 findAnchor(LocalPlayer p) {
        Vec3 eye = p.getEyePosition();
        for (int up = 0; up <= 45; up += 5) {
            Vec3 dir = Vec3.directionFromRotation(Math.max(-90, p.getXRot() - up), p.getYRot());
            HitResult hit = p.level().clip(new ClipContext(eye, eye.add(dir.scale(72)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() == HitResult.Type.BLOCK) return hit.getLocation();
        }
        return null;
    }

    private static void attach(LocalPlayer p) {
        Vec3 at = findAnchor(p);
        if (at == null) return;
        anchor = at;
        needRelease = true;   // una sola telarana por clic
        airborne = true;
        landing = 0;
        hanging = true;
        twoHands = false;
        Anim.play(p, "balanceo");
        rope = Math.max(3, at.distanceTo(p.position()));
        if (p.onGround()) p.setDeltaMovement(p.getDeltaMovement().add(0, 0.6, 0));
        send(Telaranas.SWING);
    }

    /** Pendulo: la gravedad la pone el juego, la cuerda impide alejarse. */
    private static void physics(Minecraft mc, LocalPlayer p) {
        Vec3 offset = p.position().subtract(anchor);
        double dist = offset.length();
        if (dist < 1.5) { release(p, false); return; }
        Vec3 out = offset.scale(1 / dist);
        Vec3 v = p.getDeltaMovement();

        if (mc.options.keySprint.isDown()) rope = Math.max(2.5, rope - 0.32);   // recoger
        if (mc.options.keyShift.isDown()) rope = Math.min(72, rope + 0.3);      // soltar cuerda

        // acorta sola la cuerda para no arrastrarte por el suelo
        HitResult floor = p.level().clip(new ClipContext(anchor, anchor.subtract(0, rope + 1.2, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        if (floor.getType() == HitResult.Type.BLOCK && !p.onGround()) {
            double safe = Math.max(2.5, anchor.y - floor.getLocation().y - 1.2);
            if (rope > safe) rope = Math.max(safe, rope - 0.6);
        }

        double stretch = dist - rope;
        if (stretch > 0) {                     // cuerda elastica
            double away = v.dot(out);
            double pull = Math.min(0.42, 0.55 * stretch + 1.25 * Math.max(0, away));
            v = v.subtract(out.scale(pull));
            double left = v.dot(out);
            if (stretch > rope * 0.12 && left > 0) v = v.subtract(out.scale(left));
        }
        // W adelante/atras y A/D de lado a lado, segun donde miras
        double yaw = Math.toRadians(p.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 push = Vec3.ZERO;
        if (mc.options.keyUp.isDown()) push = push.add(forward);
        if (mc.options.keyDown.isDown()) push = push.subtract(forward);
        if (mc.options.keyRight.isDown()) push = push.add(right);
        if (mc.options.keyLeft.isDown()) push = push.subtract(right);
        if (push.lengthSqr() > 0) {
            v = v.add(push.normalize().scale(0.05)).scale(1.01);
        } else {
            v = v.scale(0.985);               // sin teclas, el gancho te sostiene
        }
        if (twoHands) v = v.scale(0.985);
        if (v.length() > 2.6) v = v.normalize().scale(2.6);
        p.setDeltaMovement(v);
        p.resetFallDistance();
        if (p.tickCount % 20 == 0) send(Telaranas.SWING);

        if (mc.options.keyJump.isDown()) { release(p, true); needRelease = true; }
    }

    private static void release(LocalPlayer p, boolean boost) {
        anchor = null;
        if (boost) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * 1.25, Math.max(v.y, 0) + 0.55, v.z * 1.25);   // impulso al soltarte
        }
        if (p.getDeltaMovement().horizontalDistance() > 0.5) somersault(p);
        send(Telaranas.SWING);
    }

    private static void zip(LocalPlayer p) {
        Vec3 at = target(p);
        if (at == null) return;
        Vec3 way = at.subtract(p.position());
        anchor = null;
        p.setDeltaMovement(way.normalize().scale(Math.min(2.6, 0.8 + way.length() * 0.06)).add(0, 0.35, 0));
        airborne = true;
        landing = 0;
        somersault(p);
        cooldown = 20;
        send(Telaranas.ZIP);
    }

    @SubscribeEvent
    public static void leftClick(InputEvent.MouseButton.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (anchor == null || mc.screen != null || mc.player == null || e.getAction() != GLFW.GLFW_PRESS
                || !mc.options.keyAttack.matchesMouse(e.getButton())) return;
        twoHands = !twoHands;
        Anim.play(mc.player, twoHands ? "colgado" : "balanceo");
        film(mc, 20);
    }

    /** Colgado, el clic izquierdo no golpea ni rompe bloques. */
    @SubscribeEvent
    public static void noAttack(InputEvent.InteractionKeyMappingTriggered e) {
        if (anchor != null && e.isAttack()) {
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    // ---------- Animaciones ----------

    /** Primera persona: la mano sube y se estira hacia delante. */
    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (throwTicks <= 0) return;
        float t = Math.max(0, Math.min(1, (THROW - throwTicks + e.getPartialTick()) / THROW));
        float f = (float) Math.sin(t * Math.PI);
        PoseStack pose = e.getPoseStack();
        if (e.getHand() == InteractionHand.MAIN_HAND) {
            pose.translate(-0.25F * f, 0.3F * f, -0.35F * f);
            pose.mulPose(Axis.XP.rotationDegrees(18F * f));
        } else {
            // deshace el movimiento para no arrastrar la otra mano
            pose.mulPose(Axis.XP.rotationDegrees(-18F * f));
            pose.translate(0.25F * f, -0.3F * f, 0.35F * f);
        }
    }

    static void animate(LocalPlayer p, Power power) {
        switch (power) {
            case DISPARO, RAFAGA, RED, TIRON_ENEMIGO, LANZAMIENTO -> {
                Anim.play(p, "lanzar");
                throwTicks = THROW;
            }
            case SUPERSALTO, EMBESTIDA, IMPULSO, CARGA -> {
                anchor = null;
                airborne = true;
                somersault(p);
            }
            case PICADA -> {
                anchor = null;
                diving = true;
                airborne = true;
                Vec3 look = p.getLookAngle();
                p.setDeltaMovement(look.x * 1.2, -2.2, look.z * 1.2);
            }
            case DESCARGA, AGARRE, ONDA -> Anim.play(p, "lanzar");
            default -> Anim.play(p, "concentrar");
        }
    }

    private static void somersault(LocalPlayer p) {
        flip = 20;
        hanging = false;
        Anim.play(p, "voltereta");
        film(Minecraft.getInstance(), 22);
    }

    private static void dust(LocalPlayer p) {
        if (Low.on) return;
        for (int i = 0; i < 40; i++) {
            double angle = Math.PI * 2 * i / 40;
            p.level().addParticle(ParticleTypes.CLOUD, p.getX() + Math.cos(angle) * 0.5, p.getY() + 0.1,
                    p.getZ() + Math.sin(angle) * 0.5, Math.cos(angle) * 0.18, 0.02, Math.sin(angle) * 0.18);
        }
    }

    /** Camara en tercera persona durante la escena. */
    static void film(Minecraft mc, int ticks) {
        if (savedCamera == null) {
            savedCamera = mc.options.getCameraType();
            if (savedCamera.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        cinematic = ticks;
    }

    private static void restoreCamera(Minecraft mc) {
        if (savedCamera != null) mc.options.setCameraType(savedCamera);
        savedCamera = null;
        cinematic = 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre e) {
        if (e.getEntity() != Minecraft.getInstance().player) return;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        float yaw = e.getEntity().getYRot();
        pose.translate(0, 0.9, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(tilt));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -0.9, 0);
    }

    @SubscribeEvent
    public static void after(RenderPlayerEvent.Post e) {
        if (e.getEntity() == Minecraft.getInstance().player) e.getPoseStack().popPose();
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (Low.on) return;
        e.setRoll(e.getRoll() + roll);
        if (shake > 0) {
            float force = shake * 0.25F;
            float time = shake - (float) e.getPartialTick();
            e.setPitch(e.getPitch() + (float) Math.sin(time * 2.3F) * force);
            e.setRoll(e.getRoll() + (float) Math.cos(time * 3.1F) * force);
        }
    }

    @SubscribeEvent
    public static void fov(ComputeFovModifierEvent e) {
        if (Low.on) return;
        if (anchor == null && !diving) return;
        double speed = e.getPlayer().getDeltaMovement().length();
        e.setNewFovModifier(e.getNewFovModifier() + (float) Math.min(0.3, speed * 0.15));
    }

    @SubscribeEvent
    public static void web(RenderLevelStageEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (anchor == null || p == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        double yaw = Math.toRadians(p.getYRot());
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        Matrix3f nm = pose.last().normal();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        // side: 1 = mano derecha, -1 = mano izquierda
        for (int side = 1; side >= (twoHands ? -1 : 1); side -= 2) {
            Vec3 hand = p.getPosition(pt).add(-Math.cos(yaw) * 0.35 * side - Math.sin(yaw) * 0.3, twoHands ? 2.1 : 1.2,
                    -Math.sin(yaw) * 0.35 * side + Math.cos(yaw) * 0.3);
            Vec3 n = anchor.subtract(hand).normalize();
            for (int k = Low.on ? 0 : -1; k <= (Low.on ? 0 : 1); k++) {
                vertex(lines, m, nm, hand.add(0, k * 0.012, 0), n);
                vertex(lines, m, nm, anchor.add(0, k * 0.012, 0), n);
            }
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void vertex(VertexConsumer c, Matrix4f m, Matrix3f nm, Vec3 at, Vec3 n) {
        c.vertex(m, (float) at.x, (float) at.y, (float) at.z).color(240, 240, 245, 255)
                .normal(nm, (float) n.x, (float) n.y, (float) n.z).endVertex();
    }
}
