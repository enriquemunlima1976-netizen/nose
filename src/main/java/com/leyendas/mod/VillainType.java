package com.leyendas.mod;

public enum VillainType {
    ESCARCHA("escarcha", 180, 6, 0.27, 1.0F, 0xBFE8FF, 0x2C6FA8),
    COLOSO_ROCA("coloso_roca", 300, 12, 0.22, 1.45F, 0x6B6258, 0xE8862E),
    TOXINA("toxina", 160, 5, 0.28, 1.0F, 0x3E7D32, 0xC6F250),
    ECLIPSE("eclipse", 450, 10, 0.29, 1.2F, 0x140A24, 0xD0342C);

    public final String id;
    public final int health, damage, primary, secondary;
    public final double speed;
    public final float scale;

    VillainType(String id, int health, int damage, double speed, float scale, int primary, int secondary) {
        this.id = id;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.scale = scale;
        this.primary = primary;
        this.secondary = secondary;
    }
}
