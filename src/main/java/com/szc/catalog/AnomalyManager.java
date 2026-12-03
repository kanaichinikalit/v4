package com.szc.catalog;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Carrega as anomalias dos arquivos data/szcatalog/anomalies/*.json */
public class AnomalyManager extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private Map<ResourceLocation, AnomalyDefinition> byEntity = new HashMap<>();

    public AnomalyManager() {
        super(GSON, "anomalies");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, AnomalyDefinition> map = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            try {
                JsonObject obj = entry.getValue().getAsJsonObject();
                // "mod": "id_do_mod" -> a anomalia só é carregada se esse mod estiver instalado
                if (obj.has("mod") && !ModList.get().isLoaded(obj.get("mod").getAsString())) continue;
                ResourceLocation entity = new ResourceLocation(obj.get("entity").getAsString());
                String cls = obj.has("classification")
                        ? obj.get("classification").getAsString().toUpperCase(Locale.ROOT) : "MALKUTH";
                int reveal = obj.has("reveal_classification_at")
                        ? obj.get("reveal_classification_at").getAsInt() : 2;
                AnomalyDefinition def = new AnomalyDefinition(entity, cls, reveal,
                        obj.has("single_stage") && obj.get("single_stage").getAsBoolean());
                map.put(entity, def);
                if (obj.has("aliases")) {
                    for (JsonElement al : obj.getAsJsonArray("aliases")) {
                        map.put(new ResourceLocation(al.getAsString()), def);   // variantes contam como o mesmo bicho
                    }
                }
            } catch (Exception ex) {
                LogUtils.getLogger().error("[SZC] Erro ao ler a anomalia {}: {}", entry.getKey(), ex.toString());
            }
        }
        this.byEntity = map;
        LogUtils.getLogger().info("[SZC] {} anomalias carregadas.", map.size());
    }

    public AnomalyDefinition get(ResourceLocation entityId) {
        return entityId == null ? null : byEntity.get(entityId);
    }

    /** Lista ordenada pelo id, para o livro sempre mostrar na mesma ordem. */
    public List<AnomalyDefinition> sorted() {
        List<AnomalyDefinition> list = new ArrayList<>(new java.util.LinkedHashSet<>(byEntity.values()));
        list.sort(Comparator.comparing(d -> d.entity.toString()));
        return list;
    }
}
