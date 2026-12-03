package com.szc.catalog;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, SzcCatalog.MODID);

    public static final RegistryObject<SoundEvent> TABLET_ON = register("tablet_on");
    public static final RegistryObject<SoundEvent> TABLET_OFF = register("tablet_off");
    public static final RegistryObject<SoundEvent> TABLET_CLICK = register("tablet_click");
    public static final RegistryObject<SoundEvent> ANOMALY_ALERT = register("anomaly_alert");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> new SoundEvent(new ResourceLocation(SzcCatalog.MODID, name)));
    }
}
