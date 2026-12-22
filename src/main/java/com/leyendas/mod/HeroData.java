package com.leyendas.mod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Datos guardados en el jugador. Forge los conserva al morir. */
public final class HeroData {
    private HeroData() {}

    public static CompoundTag tag(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) {
            root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static Hero hero(Player player) {
        return Hero.byId(tag(player).getString("leyendas_heroe"));
    }

    public static void setHero(ServerPlayer player, Hero hero) {
        CompoundTag t = tag(player);
        t.putString("leyendas_heroe", hero.id);
        t.putBoolean("leyendas_modo", hero == Hero.CENTELLA);
        t.putInt("leyendas_energia", 100);
        Network.sync(player);
    }

    /** "modo" = supervelocidad, vuelo, sigilo o propulsores, segun el heroe. */
    public static boolean mode(Player player) {
        return tag(player).getBoolean("leyendas_modo");
    }

    public static void setMode(ServerPlayer player, boolean on) {
        tag(player).putBoolean("leyendas_modo", on);
        Network.sync(player);
    }

    public static int energy(Player player) {
        return tag(player).getInt("leyendas_energia");
    }

    public static void setEnergy(Player player, int value) {
        tag(player).putInt("leyendas_energia", Math.max(0, Math.min(100, value)));
    }

    /** Devuelve los ticks que faltan; si es 0, inicia la recarga. */
    public static long useCooldown(ServerPlayer player, String key, int ticks) {
        long now = player.server.overworld().getGameTime();
        long ready = tag(player).getLong("leyendas_cd_" + key);
        if (now < ready) return ready - now;
        tag(player).putLong("leyendas_cd_" + key, now + ticks);
        return 0;
    }
}
