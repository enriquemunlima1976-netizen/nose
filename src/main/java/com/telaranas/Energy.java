package com.telaranas;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

/** Energia compartida por todas las habilidades: la decide el servidor. */
public final class Energy {
    private Energy() {}

    public static final int MAX = 100;
    private static final String KEY = "telaranas_energia";
    public static int client = MAX;

    public static int get(ServerPlayer p) {
        return p.getPersistentData().contains(KEY) ? p.getPersistentData().getInt(KEY) : MAX;
    }

    public static void set(ServerPlayer p, int value) {
        p.getPersistentData().putInt(KEY, Math.max(0, Math.min(MAX, value)));
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        Telaranas.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Sync(get(p)));
    }

    /** 5 puntos por segundo. */
    public static void tick(ServerPlayer p) {
        if (p.tickCount % 10 == 0 && get(p) < MAX && !Speed.active(p)) set(p, get(p) + (p.isCreative() ? MAX : 3 - p.tickCount / 10 % 2));
    }

    public record Sync(int value) {
        static void encode(Sync m, FriendlyByteBuf b) { b.writeByte(m.value); }
        static Sync decode(FriendlyByteBuf b) { return new Sync(b.readByte()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> client = m.value);
            ctx.get().setPacketHandled(true);
        }
    }
}
