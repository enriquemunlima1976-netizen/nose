package com.leyendas.mod;

/** Copia en el cliente del estado del jugador local. */
public final class ClientState {
    private ClientState() {}

    public static Hero hero = Hero.NINGUNO;
    public static boolean mode = false;
}
