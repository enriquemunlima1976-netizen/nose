package com.leyendas.mod;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private Network() {}

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(LeyendasMod.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Cliente -> servidor: se pulso la tecla de poder 1, 2 o 3. */
    public record UsePower(int slot) {
        static void encode(UsePower m, FriendlyByteBuf buf) { buf.writeByte(m.slot); }
        static UsePower decode(FriendlyByteBuf buf) { return new UsePower(buf.readByte()); }
        static void handle(UsePower m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && player.isAlive() && !player.isSpectator()) Powers.use(player, m.slot);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: heroe actual, para el movimiento. */
    public record Sync(String hero, boolean mode) {
        static void encode(Sync m, FriendlyByteBuf buf) { buf.writeUtf(m.hero); buf.writeBoolean(m.mode); }
        static Sync decode(FriendlyByteBuf buf) { return new Sync(buf.readUtf(), buf.readBoolean()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ClientState.hero = Hero.byId(m.hero);
                ClientState.mode = m.mode;
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static void register() {
        CHANNEL.registerMessage(0, UsePower.class, UsePower::encode, UsePower::decode, UsePower::handle);
        CHANNEL.registerMessage(1, Sync.class, Sync::encode, Sync::decode, Sync::handle);
    }

    public static void sync(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new Sync(HeroData.hero(player).id, HeroData.mode(player)));
    }
}
