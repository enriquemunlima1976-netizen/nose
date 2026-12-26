package com.telaranas;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.RegistryObject;

/** El guantelete: el mod base solo trae su imagen. */
public final class HeroItems {
    private HeroItems() {}

    public static final RegistryObject<Item> GLOVE = Telaranas.ITEMS.register("guantelete",
            () -> new Item(new Item.Properties().stacksTo(1)));

    static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(GLOVE);
    }
}
