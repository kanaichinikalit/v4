package com.szc.catalog;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(SzcCatalog.MODID)
public class SzcCatalog {
    public static final String MODID = "szcatalog";

    /** Lê as anomalias de data/szcatalog/anomalies/*.json (recarrega com /reload). */
    public static final AnomalyManager ANOMALIES = new AnomalyManager();

    public SzcCatalog() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        modBus.addListener(this::commonSetup);
        MinecraftForge.EVENT_BUS.register(new ModEvents());
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(Network::init);
    }
}
