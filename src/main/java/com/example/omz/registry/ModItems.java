package com.example.omz.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "omz");

    public static final RegistryObject<Item> OMZ_SPAWN_EGG = ITEMS.register("omz_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.OMZ, 555174, 0xF0F0F0, new Item.Properties()));
    public static final RegistryObject<Item> CHRISTAL_SPAWN_EGG = ITEMS.register("christal_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.CHRISTAL, 7050159, 10119240, new Item.Properties()));
    public static final RegistryObject<Item> ROXY_SPAWN_EGG = ITEMS.register("roxy_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ROXY, 11934209, 15913923, new Item.Properties()));
    public static final RegistryObject<Item> LILY_SPAWN_EGG = ITEMS.register("lily_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.LILY, 12944035, 16245226, new Item.Properties()));

    public static final RegistryObject<Item> OMZ_PORTAL = portal("omz_portal", ModBlocks.OMZ_PORTAL);
    public static final RegistryObject<Item> CRYSTAL_PORTAL = portal("crystal_portal", ModBlocks.CRYSTAL_PORTAL);
    public static final RegistryObject<Item> ROXY_PORTAL = portal("roxy_portal", ModBlocks.ROXY_PORTAL);
    public static final RegistryObject<Item> LILY_PORTAL = portal("lily_portal", ModBlocks.LILY_PORTAL);

    public static final RegistryObject<Item> OMZ_RECIPE_PANEL = portal("omz_recipe_panel", ModBlocks.OMZ_RECIPE_PANEL);
    public static final RegistryObject<Item> CRYSTAL_RECIPE_PANEL = portal("crystal_recipe_panel", ModBlocks.CRYSTAL_RECIPE_PANEL);
    public static final RegistryObject<Item> ROXY_RECIPE_PANEL = portal("roxy_recipe_panel", ModBlocks.ROXY_RECIPE_PANEL);
    public static final RegistryObject<Item> LILY_RECIPE_PANEL = portal("lily_recipe_panel", ModBlocks.LILY_RECIPE_PANEL);

    private static RegistryObject<Item> portal(String name, RegistryObject<Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    @Mod.EventBusSubscriber(modid = "omz", bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Events {
        @SubscribeEvent
        public static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(OMZ_SPAWN_EGG);
                event.accept(CHRISTAL_SPAWN_EGG);
                event.accept(ROXY_SPAWN_EGG);
                event.accept(LILY_SPAWN_EGG);
            }
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(OMZ_PORTAL);
                event.accept(CRYSTAL_PORTAL);
                event.accept(ROXY_PORTAL);
                event.accept(LILY_PORTAL);
                event.accept(OMZ_RECIPE_PANEL);
                event.accept(CRYSTAL_RECIPE_PANEL);
                event.accept(ROXY_RECIPE_PANEL);
                event.accept(LILY_RECIPE_PANEL);
            }
        }
    }
}
