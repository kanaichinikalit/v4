package com.szc.catalog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.registries.ForgeRegistries;

public class ModEvents {

    @SubscribeEvent
    public void onReloadListeners(AddReloadListenerEvent event) {
        event.addListener(SzcCatalog.ANOMALIES);
    }

    /** Primeira vez que o jogador entra: ganha o tablet. */
    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (PlayerData.wasGiven(player)) return;
        PlayerData.setGiven(player);
        ItemStack book = new ItemStack(ModItems.TABLET.get());
        if (!player.getInventory().add(book)) {
            player.drop(book, false);
        }
        player.displayClientMessage(Component.translatable("msg.szcatalog.welcome"), false);
    }

    /** Mantém o progresso depois de morrer. */
    @SubscribeEvent
    public void onClone(PlayerEvent.Clone event) {
        CompoundTag old = event.getOriginal().getPersistentData();
        if (old.contains(PlayerData.ROOT)) {
            event.getEntity().getPersistentData().put(PlayerData.ROOT, old.getCompound(PlayerData.ROOT).copy());
        }
    }

    /** Estágio 1: o jogador olhou para a anomalia (dentro do campo de visão e com linha de visão livre). */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (player.tickCount % 10 != 0) return;
        if (!player.getInventory().hasAnyOf(java.util.Set.of(ModItems.TABLET.get()))) return;   // sem o tablet não registra nada

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        for (LivingEntity target : player.level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(40.0D), e -> e != player && e.isAlive())) {
            ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
            AnomalyDefinition def = SzcCatalog.ANOMALIES.get(id);
            if (def == null) continue;
            id = def.entity;   // variantes viram o bicho principal
            if (PlayerData.getStage(player, id) >= (def.singleStage ? 2 : 1)) continue;

            Vec3 toTarget = target.getEyePosition().subtract(eye);
            if (toTarget.length() > 40.0D) continue;
            if (look.dot(toTarget.normalize()) < 0.80D) continue;   // ~37 graus
            if (!player.hasLineOfSight(target)) continue;

            if (PlayerData.raise(player, id, 1)) {
                player.playNotifySound(ModSounds.ANOMALY_ALERT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            if (def.singleStage) PlayerData.raise(player, id, 2);   // um nível só: ver já libera tudo
        }
    }

    /** Estágio 2: o jogador matou a anomalia (inclusive com flechas) e ganha o nome e a foto. */
    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
        AnomalyDefinition def = SzcCatalog.ANOMALIES.get(id);
        if (def == null) return;
        id = def.entity;

        PlayerData.raise(player, id, 1);
        if (PlayerData.raise(player, id, 2)) {
            Component name = Component.translatable("anomaly.szcatalog." + id.getNamespace() + "." + id.getPath() + ".name");
            player.displayClientMessage(Component.translatable("msg.szcatalog.catalogued", name), true);
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 0.7F);
        }
    }
}
