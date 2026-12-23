package com.telaranas;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

/** Guantes lanzatelaranas que se llevan puestos en las manos. */
public final class Gloves {
    private Gloves() {}

    private static final String KEY = "telaranas_guantes";
    /** Ids de los jugadores con guantes, en el cliente. */
    public static final Set<Integer> CLIENT = new HashSet<>();

    public static class GloveItem extends Item {
        public GloveItem() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer p && !worn(p)) {
                set(p, true);
                stack.shrink(1);
                p.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 1F, 1.1F);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    private static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean worn(Player p) {
        return p.level().isClientSide ? CLIENT.contains(p.getId()) : data(p).getBoolean(KEY);
    }

    private static void set(ServerPlayer p, boolean on) {
        data(p).putBoolean(KEY, on);
        sync(p);
    }

    public static void unequip(ServerPlayer p) {
        if (!worn(p)) return;
        set(p, false);
        ItemStack stack = new ItemStack(HeroItems.GLOVES.get());
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    public static void sync(ServerPlayer p) {
        Telaranas.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new Sync(p.getId(), worn(p)));
    }

    static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer) {
            Telaranas.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), new Sync(target.getId(), worn(target)));
        }
    }

    static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p);
    }

    static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p);
    }

    public record Sync(int id, boolean on) {
        static void encode(Sync m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeBoolean(m.on); }
        static Sync decode(FriendlyByteBuf b) { return new Sync(b.readInt(), b.readBoolean()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                if (m.on) CLIENT.add(m.id); else CLIENT.remove(m.id);
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
