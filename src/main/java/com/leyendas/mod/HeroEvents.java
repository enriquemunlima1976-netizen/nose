package com.leyendas.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = LeyendasMod.MODID)
public final class HeroEvents {
    private HeroEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.player instanceof ServerPlayer sp) {
            Powers.tick(sp);
        } else if (event.player.level().isClientSide && event.player.isLocalPlayer()) {
            move(event.player);
        }
    }

    /** El movimiento del jugador se calcula en el cliente. */
    private static void move(Player p) {
        Vec3 v = p.getDeltaMovement();
        if (ClientState.hero == Hero.CENTELLA && ClientState.mode && p.isSprinting() && !p.isShiftKeyDown()) {
            BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.1, p.getZ());
            if (p.level().getFluidState(below).is(FluidTags.WATER) && !p.isUnderWater() && v.y <= 0) {
                p.setDeltaMovement(v.x, p.isInWater() ? 0.1 : 0, v.z);
                p.setOnGround(true);
            }
        } else if (ClientState.hero == Hero.TEJESOMBRAS && p.horizontalCollision) {
            p.setDeltaMovement(v.x, p.isShiftKeyDown() ? 0 : 0.2, v.z);
            p.resetFallDistance();
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && HeroData.hero(sp) != Hero.NINGUNO) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sync(event.getEntity());
    }

    private static void sync(Player player) {
        if (player instanceof ServerPlayer sp) Network.sync(sp);
    }
}
