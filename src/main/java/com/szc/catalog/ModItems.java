package com.szc.catalog;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SzcCatalog.MODID);

    public static final RegistryObject<Item> TABLET = ITEMS.register("tablet",
            () -> new TabletItem(new Item.Properties().stacksTo(1).tab(CreativeModeTab.TAB_MISC)));
}
