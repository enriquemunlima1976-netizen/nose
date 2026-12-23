package com.telaranas;

import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.ForgeRegistries;

@Mod(Telaranas.MODID)
public class Telaranas {
    public static final String MODID = "telaranas";
    private static final java.util.Set<String> SHOOTERS = java.util.Set.of(
            "powers_heroes_infinity_war:shoot", "powers_heroes_infinity_war:fwofemowf", "powers_heroes_infinity_war:wed");
    private static final String VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Copia del modo en el cliente. */
    public static boolean clientSwingMode = false;

    public static final int TOGGLE = 0, SWING = 1, ZIP = 2, DIVE = 3, UNEQUIP = 4;

    public record Action(int id) {
        static void encode(Action m, FriendlyByteBuf b) { b.writeByte(m.id); }
        static Action decode(FriendlyByteBuf b) { return new Action(b.readByte()); }
        static void handle(Action m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && p.isAlive()) act(p, m.id);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record Mode(boolean swing) {
        static void encode(Mode m, FriendlyByteBuf b) { b.writeBoolean(m.swing); }
        static Mode decode(FriendlyByteBuf b) { return new Mode(b.readBoolean()); }
        static void handle(Mode m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> clientSwingMode = m.swing);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final RegistryObject<Item> FLUID = ITEMS.register("spiderweb_fluid", () -> new Item(new Item.Properties()));
    public static final RegistryObject<EntityType<WebShot>> SHOT = ENTITIES.register("spiderweb_fluid", () -> EntityType.Builder
            .<WebShot>of(WebShot::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10)
            .build("spiderweb_fluid"));

    public Telaranas() {
        HeroItems.SHIELD.getId(); // carga los objetos antes de registrar
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HeroItems::tabs);
        ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus());
        CHANNEL.registerMessage(0, Action.class, Action::encode, Action::decode, Action::handle);
        CHANNEL.registerMessage(1, Mode.class, Mode::encode, Mode::decode, Mode::handle);
        CHANNEL.registerMessage(4, Gloves.Sync.class, Gloves.Sync::encode, Gloves.Sync::decode, Gloves.Sync::handle);
        MinecraftForge.EVENT_BUS.addListener(Gloves::onTrack);
        MinecraftForge.EVENT_BUS.addListener(Gloves::onRespawn);
        MinecraftForge.EVENT_BUS.addListener(Gloves::onDimension);
        CHANNEL.registerMessage(3, Energy.Sync.class, Energy.Sync::encode, Energy.Sync::decode, Energy.Sync::handle);
        CHANNEL.registerMessage(2, Power.Use.class, Power.Use::encode, Power.Use::decode, Power.Use::handle);
        MinecraftForge.EVENT_BUS.addListener(this::onUse);
        MinecraftForge.EVENT_BUS.addListener(this::onFall);
        MinecraftForge.EVENT_BUS.addListener(this::onTick);
        MinecraftForge.EVENT_BUS.addListener(this::onLogin);
    }

    public static boolean isShooter(ItemStack stack) {
        return SHOOTERS.contains(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())));
    }

    public static boolean holding(Player p) {
        return isShooter(p.getMainHandItem()) || isShooter(p.getOffhandItem()) || Gloves.worn(p);
    }

    private static boolean swingMode(Player p) {
        return p.level().isClientSide ? clientSwingMode : p.getPersistentData().getBoolean("telaranas_modo");
    }

    /** Sustituye el uso original: dispara spiderweb fluid, o nada si se balancea. */
    private void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!isShooter(e.getItemStack())) return;
        Player p = e.getEntity();
        boolean held = false;
        if (!p.level().isClientSide) {
            // mantener pulsado repite el evento cada 4 ticks
            long now = p.level().getGameTime();
            held = now - p.getPersistentData().getLong("telaranas_clic") <= 6;
            p.getPersistentData().putLong("telaranas_clic", now);
        }
        if (!p.level().isClientSide && !held && !swingMode(p) && !p.getCooldowns().isOnCooldown(e.getItemStack().getItem())) {
            WebShot shot = new WebShot(p.level(), p);
            shot.shootFromRotation(p, p.getXRot(), p.getYRot(), 0F, 2.8F, 0.5F);
            p.level().addFreshEntity(shot);
            p.getCooldowns().addCooldown(e.getItemStack().getItem(), 8);
            p.level().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1F, 1.6F);
        }
        e.setCancellationResult(InteractionResult.CONSUME);
        e.setCanceled(true);
    }

    private static void act(ServerPlayer p, int id) {
        if (id == UNEQUIP) {
            Gloves.unequip(p);
            return;
        }
        if (!holding(p)) return;
        long now = p.level().getGameTime();
        if (id == TOGGLE) {
            boolean swing = !swingMode(p);
            p.getPersistentData().putBoolean("telaranas_modo", swing);
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Mode(swing));
            p.displayClientMessage(Component.translatable(swing ? "msg.telaranas.balanceo" : "msg.telaranas.disparo"), true);
            return;
        }
        // 5 segundos sin dano de caida tras usar una telarana
        p.getPersistentData().putLong("telaranas_seguro", now + 100);
        if (id == DIVE) p.getPersistentData().putBoolean("telaranas_picada", true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1F, 1.4F);
    }

    private void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Energy.tick(p);
        Speed.tick(p);
        if (!p.getPersistentData().getBoolean("telaranas_picada") || !(p.onGround() || p.isInWater())) return;
        p.getPersistentData().putBoolean("telaranas_picada", false);
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(5),
                t -> t != p && !t.isAlliedTo(p))) {
            t.hurt(p.damageSources().playerAttack(p), 10F);
            t.knockback(1.4, p.getX() - t.getX(), p.getZ() - t.getZ());
        }
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY(), p.getZ(), 10, 2, 0.2, 2, 0);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    private void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p
                && (p.getPersistentData().getBoolean("telaranas_picada")
                || p.level().getGameTime() < p.getPersistentData().getLong("telaranas_seguro"))) {
            e.setCanceled(true);
        }
    }

    private void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Mode(swingMode(p)));
            Energy.sync(p);
            Gloves.sync(p);
        }
    }
}
