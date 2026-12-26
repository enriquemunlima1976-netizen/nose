package com.telaranas;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

/** Modo de bajo rendimiento; se recuerda entre partidas. */
public final class Low {
    private Low() {}

    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("telaranas_ahorro.txt");
    public static boolean on = Files.exists(FILE);

    public static void toggle() {
        on = !on;
        try {
            if (on) Files.writeString(FILE, "ahorro"); else Files.deleteIfExists(FILE);
        } catch (java.io.IOException ignored) {
            // si no se puede guardar, vale solo para esta partida
        }
    }
}
