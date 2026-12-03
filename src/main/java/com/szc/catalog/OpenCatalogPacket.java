package com.szc.catalog;

import com.szc.catalog.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Servidor -> cliente: manda a lista de anomalias e o estágio de cada uma para abrir o livro. */
public class OpenCatalogPacket {

    public record Entry(ResourceLocation entity, String classification, int stage) {}

    public final List<Entry> entries;
    public final boolean firstBoot;

    public OpenCatalogPacket(List<Entry> entries, boolean firstBoot) {
        this.entries = entries;
        this.firstBoot = firstBoot;
    }

    public static void encode(OpenCatalogPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.firstBoot);
        buf.writeVarInt(msg.entries.size());
        for (Entry e : msg.entries) {
            buf.writeResourceLocation(e.entity());
            buf.writeUtf(e.classification());
            buf.writeVarInt(e.stage());
        }
    }

    public static OpenCatalogPacket decode(FriendlyByteBuf buf) {
        boolean firstBoot = buf.readBoolean();
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(new Entry(buf.readResourceLocation(), buf.readUtf(), buf.readVarInt()));
        }
        return new OpenCatalogPacket(list, firstBoot);
    }

    public static void handle(OpenCatalogPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openTablet(msg.entries, msg.firstBoot)));
        ctx.get().setPacketHandled(true);
    }
}
