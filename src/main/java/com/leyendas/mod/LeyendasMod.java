package com.leyendas.mod;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(LeyendasMod.MODID)
public class LeyendasMod {
    public static final String MODID = "leyendas";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final RegistryObject<Item> CENTELLA = emblem(Hero.CENTELLA);
    public static final RegistryObject<Item> COLOSO = emblem(Hero.COLOSO);
    public static final RegistryObject<Item> TEJESOMBRAS = emblem(Hero.TEJESOMBRAS);
    public static final RegistryObject<Item> FORJADOR = emblem(Hero.FORJADOR);

    private static RegistryObject<Item> emblem(Hero hero) {
        return ITEMS.register("emblema_" + hero.id, () -> new EmblemItem(hero));
    }

    public LeyendasMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Villains.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::addToTabs);
        Network.register();
    }

    private void addToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(CENTELLA);
            event.accept(COLOSO);
            event.accept(TEJESOMBRAS);
            event.accept(FORJADOR);
        }
    }
}
