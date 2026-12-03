package com.szc.catalog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Guarda o progresso do jogador no NBT persistente dele (sobrevive a mortes e a relogar). */
public class PlayerData {
    public static final String ROOT = "szcatalog";

    public static CompoundTag root(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(ROOT)) {
            data.put(ROOT, new CompoundTag());
        }
        return data.getCompound(ROOT);
    }

    public static boolean wasGiven(Player player) {
        return root(player).getBoolean("given");
    }

    public static void setGiven(Player player) {
        root(player).putBoolean("given", true);
    }

    /** Já ligou o tablet alguma vez? (a primeira vez mostra a introdução com as opções) */
    public static boolean hasBooted(Player player) {
        return root(player).getBoolean("booted");
    }

    public static void setBooted(Player player) {
        root(player).putBoolean("booted", true);
    }

    /** 0 = desconhecida, 1 = observada, 2 = catalogada (morta pelo jogador). */
    public static int getStage(Player player, ResourceLocation id) {
        return root(player).getCompound("stages").getInt(id.toString());
    }

    /** Sobe o estágio (nunca desce). Retorna true se mudou. */
    public static boolean raise(Player player, ResourceLocation id, int stage) {
        CompoundTag r = root(player);
        if (!r.contains("stages")) {
            r.put("stages", new CompoundTag());
        }
        CompoundTag stages = r.getCompound("stages");
        if (stages.getInt(id.toString()) >= stage) {
            return false;
        }
        stages.putInt(id.toString(), stage);
        return true;
    }
}
