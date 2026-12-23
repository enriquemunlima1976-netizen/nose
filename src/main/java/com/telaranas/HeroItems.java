package com.telaranas;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.RegistryObject;

/** Objetos que usan las texturas del mod original. */
public final class HeroItems {
    private HeroItems() {}

    public static final RegistryObject<Item> HELMET = armor("flash_helmet", ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> CHEST = armor("flash_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> LEGS = armor("flash_leggings", ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> BOOTS = armor("flash_boots", ArmorItem.Type.BOOTS);
    public static final RegistryObject<Item> SHIELD = Telaranas.ITEMS.register("escudo",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> GLOVE = Telaranas.ITEMS.register("guantelete",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> GLOVES = Telaranas.ITEMS.register("guantes", Gloves.GloveItem::new);

    private static RegistryObject<Item> armor(String name, ArmorItem.Type type) {
        return Telaranas.ITEMS.register(name, () -> new ArmorItem(ArmorMaterials.IRON, type, new Item.Properties()) {
            @Override
            public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String layer) {
                return "powers_heroes_infinity_war:textures/models/armor/armor___layer_" + (slot == EquipmentSlot.LEGS ? 2 : 1) + ".png";
            }
        });
    }

    static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() != CreativeModeTabs.COMBAT) return;
        e.accept(HELMET);
        e.accept(CHEST);
        e.accept(LEGS);
        e.accept(BOOTS);
        e.accept(SHIELD);
        e.accept(GLOVE);
        e.accept(GLOVES);
    }
}
