package com.szc.catalog.client;

import com.szc.catalog.OpenCatalogPacket;
import net.minecraft.client.Minecraft;

import java.util.List;

/** Só é carregada no cliente (por isso fica separada). */
public class ClientHooks {
    public static void openTablet(List<OpenCatalogPacket.Entry> entries, boolean firstBoot) {
        Minecraft.getInstance().setScreen(new TabletScreen(entries, firstBoot));
    }
}
