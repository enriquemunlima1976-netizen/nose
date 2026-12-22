package com.leyendas.mod;

public enum Hero {
    NINGUNO("ninguno"),
    CENTELLA("centella"),
    COLOSO("coloso"),
    TEJESOMBRAS("tejesombras"),
    FORJADOR("forjador");

    public final String id;

    Hero(String id) {
        this.id = id;
    }

    public static Hero byId(String id) {
        for (Hero h : values()) {
            if (h.id.equals(id)) return h;
        }
        return NINGUNO;
    }
}
