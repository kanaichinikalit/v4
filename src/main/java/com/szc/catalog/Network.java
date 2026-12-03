package com.szc.catalog;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;

public class Network {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SzcCatalog.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static void init() {
        CHANNEL.registerMessage(0, OpenCatalogPacket.class,
                OpenCatalogPacket::encode, OpenCatalogPacket::decode, OpenCatalogPacket::handle);
    }

    /** Monta a lista do jogador e manda abrir o tablet. A classificação só vai se já estiver liberada. */
    public static void openFor(ServerPlayer player) {
        List<OpenCatalogPacket.Entry> list = new ArrayList<>();
        for (AnomalyDefinition def : SzcCatalog.ANOMALIES.sorted()) {
            int stage = PlayerData.getStage(player, def.entity);
            String cls = stage >= def.revealAt ? def.classification : "";
            list.add(new OpenCatalogPacket.Entry(def.entity, cls, stage));
        }
        boolean firstBoot = !PlayerData.hasBooted(player);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenCatalogPacket(list, firstBoot));
        PlayerData.setBooted(player);
    }
}
