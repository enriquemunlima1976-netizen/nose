package com.leyendas.mod;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Villains {
    private Villains() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, LeyendasMod.MODID);

    public static final Map<VillainType, RegistryObject<EntityType<Villain>>> TYPES = new EnumMap<>(VillainType.class);
    public static final Map<VillainType, RegistryObject<Item>> EGGS = new EnumMap<>(VillainType.class);

    static {
        for (VillainType v : VillainType.values()) {
            RegistryObject<EntityType<Villain>> type = ENTITIES.register(v.id, () -> EntityType.Builder
                    .<Villain>of((t, level) -> new Villain(t, level, v), MobCategory.MONSTER)
                    .sized(0.6F * v.scale, 1.95F * v.scale)
                    .clientTrackingRange(10)
                    .build(v.id));
            TYPES.put(v, type);
            EGGS.put(v, LeyendasMod.ITEMS.register(v.id + "_spawn_egg",
                    () -> new ForgeSpawnEggItem(type, v.primary, v.secondary, new Item.Properties())));
        }
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener(Villains::attributes);
        bus.addListener(Villains::tabs);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        TYPES.forEach((v, type) -> event.put(type.get(), Villain.attributes(v).build()));
    }

    private static void tabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) EGGS.values().forEach(event::accept);
    }
}
