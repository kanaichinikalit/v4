package com.szc.catalog.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.szc.catalog.ModSounds;
import com.szc.catalog.OpenCatalogPacket;
import com.szc.catalog.SzcCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * O Tablet SZC.
 * Ligando: som + tela piscando -> logo. Na primeira vez mostra a introdução com as opções.
 * Depois: menu inicial (opções) -> Catálogo de Anomalias.
 */
public class TabletScreen extends Screen {

    private enum View { BOOT, WELCOME, HOME, CATALOG, CLASSES }

    private static final ResourceLocation FRAME = new ResourceLocation(SzcCatalog.MODID, "textures/gui/tablet_frame.png");
    private static final ResourceLocation LOGO = new ResourceLocation(SzcCatalog.MODID, "textures/gui/logo.png");

    // tamanho da imagem da moldura e posição da tela (preta) dentro dela
    private static final int FRAME_W = 512, FRAME_H = 384;
    private static final int SX = 80, SY = 88, SW = 352, SH = 248;

    private static final float BOOT_END = 74F;     // ticks até terminar a abertura

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFB4B4B4;
    private static final int DIM = 0xFF6E6E6E;
    private static final int RED = 0xFFC8102E;
    private static final int LINE = 0xFF6A6A6A;

    private final List<OpenCatalogPacket.Entry> entries;
    private final boolean firstBoot;

    private View view = View.BOOT;
    private int ticks = 0;
    private int viewTicks = 0;
    private boolean soundPlayed = false;

    private int fx, fy, frameW, frameH;
    private int sl, st, sr, sb;      // retângulo da tela, em coordenadas da GUI

    private int selected = 0;
    private final List<OpenCatalogPacket.Entry> shown = new java.util.ArrayList<>();
    private String query = "";
    private long viewSince = 0L;
    private int clsFilter = 0;   // 0 = todas as classes
    private int scroll = 0;
    private int classSel = 0;
    private int lastSel = -1, detailScroll = 0, detailMax = 0, classScroll = 0, classMax = 0, lastMx = 0, lastMy = 0;
    private final Map<ResourceLocation, LivingEntity> entityCache = new HashMap<>();

    // ordenadas por nivel de risco (do menor para o maior)
    private static final String[] CLS = {"MALKUTH", "YESOD", "TIFERET", "GEVURAH", "DAATH"};
    private static final int[] CLS_LEVEL = {1, 2, 3, 4, 5};
    private static final String[] RISK = {"NULO", "BAIXO", "MODERADO", "ELEVADO", "ALTO", "EXTREMO"};

    public TabletScreen(List<OpenCatalogPacket.Entry> entries, boolean firstBoot) {
        super(Component.translatable("gui.szcatalog.title"));
        this.entries = entries;
        refilter();
        this.firstBoot = firstBoot;
        this.view = firstBoot ? View.BOOT : View.HOME;
    }

    // ------------------------------------------------------------------ setup

    @Override
    protected void init() {
        float scale = Math.min((this.width - 16F) / FRAME_W, (this.height - 16F) / FRAME_H);
        frameW = (int) (FRAME_W * scale);
        frameH = (int) (FRAME_H * scale);
        fx = (this.width - frameW) / 2;
        fy = (this.height - frameH) / 2;
        sl = fx + (int) (SX * scale);
        st = fy + (int) (SY * scale);
        sr = sl + (int) (SW * scale);
        sb = st + (int) (SH * scale);
        if (!soundPlayed) {
            soundPlayed = true;
            play(ModSounds.TABLET_ON.get());
        }
    }

    private void play(SoundEvent sound) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;   // o ESC é tratado em keyPressed
    }

    @Override
    public void onClose() {
        play(ModSounds.TABLET_OFF.get());
        super.onClose();
    }

    @Override
    public void tick() {
        ticks++;
        viewTicks++;
        if (view == View.BOOT && ticks >= BOOT_END) {
            setView(firstBoot ? View.WELCOME : View.HOME);
        }
    }

    private void setView(View v) {
        view = v;
        viewTicks = 0;
        viewSince = System.currentTimeMillis();
    }

    private static int argb(int a, int r, int g, int b) {
        return (Mth.clamp(a, 0, 255) << 24) | (r << 16) | (g << 8) | b;
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(PoseStack ps, int mouseX, int mouseY, float pt) {
        this.renderBackground(ps);
        lastMx = mouseX;
        lastMy = mouseY;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.setShaderTexture(0, FRAME);
        blit(ps, fx, fy, frameW, frameH, 0F, 0F, FRAME_W, FRAME_H, FRAME_W, FRAME_H);

        // tudo da tela fica recortado dentro da área preta
        double gs = this.minecraft.getWindow().getGuiScale();
        int winH = this.minecraft.getWindow().getHeight();
        RenderSystem.enableScissor((int) (sl * gs), (int) (winH - sb * gs), (int) ((sr - sl) * gs), (int) ((sb - st) * gs));

        float t = ticks + pt;
        switch (view) {
            case BOOT -> renderBoot(ps, t);
            case WELCOME -> renderWelcome(ps, t);
            case HOME -> renderHome(ps, mouseX, mouseY);
            case CATALOG -> renderCatalog(ps);
            case CLASSES -> renderClasses(ps);
        }

        RenderSystem.disableScissor();
        super.render(ps, mouseX, mouseY, pt);
    }

    /** Liga: linha de luz abrindo, tela piscando, logo aparecendo. */
    private void renderBoot(PoseStack ps, float t) {
        int w = sr - sl, h = sb - st, cx = (sl + sr) / 2, cy = (st + sb) / 2;
        fill(ps, sl, st, sr, sb, 0xFF000000);

        if (t < 8F) {
            float open = Mth.clamp(t / 8F, 0F, 1F);
            int half = Math.max(1, (int) (open * h / 2F));
            fill(ps, sl, cy - half, sr, cy + half, argb((int) (255 * (1F - open * 0.6F)), 225, 230, 240));
        } else if (t < 30F) {
            float f = (float) (0.5D + 0.5D * Math.sin(t * 2.9D) * Math.sin(t * 7.7D + 1.3D));
            int a = (int) (Mth.clamp(f, 0F, 1F) * (t < 22F ? 150 : 60));
            fill(ps, sl, st, sr, sb, argb(a, 210, 215, 225));
            for (int i = 0; i < 4; i++) {
                int by = st + (int) ((t * 9F + i * 37F) % h);
                fill(ps, sl, by, sr, Math.min(sb, by + 2), argb(90, 255, 255, 255));
            }
        }

        // logo
        float la = Mth.clamp((t - 24F) / 12F, 0F, 1F) * (1F - Mth.clamp((t - (BOOT_END - 8F)) / 8F, 0F, 1F));
        if (la > 0F) {
            int size = (int) (h * 0.66F);
            int lx = cx - size / 2, ly = cy - size / 2 - 6;
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, LOGO);
            if (t < 34F) {   // falha de imagem logo que o logo aparece
                RenderSystem.setShaderColor(1F, 0.25F, 0.25F, la * 0.5F);
                blit(ps, lx + 2, ly, size, size, 0F, 0F, 256, 256, 256, 256);
            }
            RenderSystem.setShaderColor(1F, 1F, 1F, la);
            blit(ps, lx, ly, size, size, 0F, 0F, 256, 256, 256, 256);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }

        // barra de inicialização
        if (t >= 24F) {
            int bw = (int) (w * 0.5F), bx = cx - bw / 2, by = sb - 14;
            fill(ps, bx - 1, by - 1, bx + bw + 1, by + 5, 0xFFB4B4B4);
            fill(ps, bx, by, bx + bw, by + 4, 0xFF000000);
            fill(ps, bx, by, bx + (int) (bw * Mth.clamp((t - 24F) / (BOOT_END - 24F), 0F, 1F)), by + 4, 0xFFFFFFFF);
            dc(ps, "INICIALIZANDO...", cx, by - 12, GRAY);
        }
    }

    /** Primeira vez: introdução digitando, listando as opções. */
    private void renderWelcome(PoseStack ps, float t) {
        fill(ps, sl, st, sr, sb, 0xFF000000);
        String name = this.minecraft.player != null ? this.minecraft.player.getName().getString() : "AGENTE";
        String[] lines = {
                "SZC // REGISTRO DE AGENTE",
                "BEM-VINDO, " + name.toUpperCase(Locale.ROOT) + ".",
                "",
                "AGENTE ....... " + name.toUpperCase(Locale.ROOT),
                "ACESSO ....... NÍVEL 1 // CONCEDIDO",
                "TERMINAL ..... TABLET SZC-000",
                "",
                "OPÇÕES DISPONÍVEIS:",
                "  [1] CATÁLOGO DE ANOMALIAS",
                "  [2] CLASSES DE RISCO",
                "  [3] ENCERRAR SESSÃO"
        };
        int chars = (int) ((viewTicks + (t - ticks)) * 2.2F);
        int y = st + 12;
        boolean done = true;
        for (String line : lines) {
            if (chars <= 0) { done = false; break; }
            String shown = line.length() <= chars ? line : line.substring(0, chars);
            dr(ps, shown, sl + 12, y, (line.startsWith("SZC") || line.startsWith("BEM")) ? WHITE : (line.startsWith("  [") ? WHITE : GRAY));
            if (line.length() > chars) { done = false; break; }
            chars -= line.length() + 2;
            y += 11;
        }
        fill(ps, sl + 8, st + 36, sr - 8, st + 37, LINE);
        if (done && ((int) (t / 10F)) % 2 == 0) {
            dc(ps, "[ CLIQUE PARA CONTINUAR ]", (sl + sr) / 2, sb - 16, WHITE);
        }
    }

    /** Menu inicial com as opções. */
    private void renderHome(PoseStack ps, int mx, int my) {
        fill(ps, sl, st, sr, sb, 0xFF000000);
        int cx = (sl + sr) / 2;
        dc(ps, "SZC // TERMINAL", cx, st + 8, WHITE);
        fill(ps, sl + 8, st + 20, sr - 8, st + 21, LINE);
        String[] opts = {"[1] CATÁLOGO DE ANOMALIAS", "[2] CLASSES DE RISCO", "[3] ENCERRAR SESSÃO"};
        for (int i = 0; i < opts.length; i++) {
            int x0 = sl + 24, x1 = sr - 24, y0 = st + 36 + i * 26, y1 = y0 + 20;
            boolean hover = mx >= x0 && mx < x1 && my >= y0 && my < y1;
            fill(ps, x0, y0, x1, y1, hover ? 0xFF4A0912 : 0xFF0A0A0A);
            fill(ps, x0, y0, x1, y0 + 1, LINE); fill(ps, x0, y1 - 1, x1, y1, LINE);
            fill(ps, x0, y0, x0 + 1, y1, LINE); fill(ps, x1 - 1, y0, x1, y1, LINE);
            if (hover) fill(ps, x0, y0, x0 + 3, y1, RED);
            dr(ps, opts[i], x0 + 10, y0 + 6, hover ? 0xFFFFFFFF : WHITE);
        }
        dr(ps, "ESC SAIR", sl + 8, sb - 12, DIM);
        long done = entries.stream().filter(e -> e.stage() >= 2).count();
        String info = "ANOMALIAS CATALOGADAS: " + done + "/" + entries.size();
        dr(ps, info, sr - 8 - this.font.width(term(info)), sb - 12, GRAY);
    }

    // ------------------------------------------------------------------ texto escalado

    private static final ResourceLocation TERM = new ResourceLocation(SzcCatalog.MODID, "terminal");

    private static MutableComponent term(String str) {
        return Component.literal(str).withStyle(st -> st.withFont(TERM));
    }

    private static MutableComponent term(Component c) {
        return Component.empty().append(c).withStyle(st -> st.withFont(TERM));
    }

    private void dr(PoseStack ps, String str, float x, float y, int color) {
        this.font.draw(ps, term(str), x, y, color);
    }

    private void dc(PoseStack ps, String str, float cx, float y, int color) {
        this.font.draw(ps, term(str), cx - this.font.width(term(str)) / 2F, y, color);
    }

    private float ts() { return Mth.clamp((sr - sl) / 340F, 0.6F, 1F); }
    private int lh() { return Math.round(9 * ts()) + 2; }
    private int tw(String str) { return (int) (this.font.width(term(str)) * ts()); }

    private void tdraw(PoseStack ps, String str, float x, float y, int color) {
        ps.pushPose();
        ps.translate(x, y, 0);
        ps.scale(ts(), ts(), 1F);
        this.font.draw(ps, term(str), 0F, 0F, color);
        ps.popPose();
    }

    private void tdraw(PoseStack ps, FormattedCharSequence seq, float x, float y, int color) {
        ps.pushPose();
        ps.translate(x, y, 0);
        ps.scale(ts(), ts(), 1F);
        this.font.draw(ps, seq, 0F, 0F, color);
        ps.popPose();
    }

    private void tdrawC(PoseStack ps, String str, float cx, float y, int color) {
        tdraw(ps, str, cx - tw(str) / 2F, y, color);
    }

    private String fit(String str, int px) {
        int max = (int) (px / ts());
        if (this.font.width(term(str)) <= max) return str;
        while (str.length() > 1 && this.font.width(term(str + "..")) > max) str = str.substring(0, str.length() - 1);
        return str + "..";
    }

    private int para(PoseStack ps, Component c, int x, int y, int px, int color) {
        for (FormattedCharSequence l : this.font.split(term(c), Math.max(20, (int) (px / ts())))) {
            tdraw(ps, l, x, y, color);
            y += lh();
        }
        return y;
    }

    private int label(PoseStack ps, String str, int x, int y) {
        tdraw(ps, str, x, y, RED);
        return y + lh();
    }

    private int riskBar(PoseStack ps, int x, int y, int level, int color) {
        int sz = Math.max(5, Math.round(8 * ts()));
        int h = Math.max(3, sz / 2);
        for (int i = 0; i < 5; i++) {
            fill(ps, x + i * (sz + 2), y, x + i * (sz + 2) + sz, y + h, i < level ? color : 0xFF1E1F22);
        }
        return h;
    }

    private int levelOf(String cls) {
        for (int i = 0; i < CLS.length; i++) if (CLS[i].equalsIgnoreCase(cls)) return CLS_LEVEL[i];
        return 0;
    }

    private void scissor(int x0, int y0, int x1, int y1) {
        double gs = this.minecraft.getWindow().getGuiScale();
        int winH = this.minecraft.getWindow().getHeight();
        RenderSystem.enableScissor((int) (x0 * gs), (int) (winH - y1 * gs), Math.max(1, (int) ((x1 - x0) * gs)), Math.max(1, (int) ((y1 - y0) * gs)));
    }

    private LivingEntity entityFor(ResourceLocation id) {
        if (entityCache.containsKey(id)) return entityCache.get(id);
        LivingEntity res = null;
        try {
            if (ForgeRegistries.ENTITY_TYPES.containsKey(id) && this.minecraft.level != null) {
                EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(id);
                Entity en = type == null ? null : type.create(this.minecraft.level);
                if (en instanceof LivingEntity le) res = le;
            }
        } catch (Throwable ignored) {
        }
        entityCache.put(id, res);
        return res;
    }

    private void drawPhoto(PoseStack ps, OpenCatalogPacket.Entry e, int px, int py, int size) {
        fill(ps, px - 1, py - 1, px + size + 1, py + size + 1, 0xFFC8102E);
        fill(ps, px, py, px + size, py + size, 0xFF050506);
        if (e.stage() < 2) {
            tdrawC(ps, "?", px + size / 2F, py + size / 2F - 4, LINE);
            return;
        }
        ResourceLocation tex = new ResourceLocation(SzcCatalog.MODID,
                "textures/anomalies/" + e.entity().getNamespace() + "/" + e.entity().getPath() + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(tex).isPresent()) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            RenderSystem.setShaderTexture(0, tex);
            blit(ps, px, py, size, size, 0F, 0F, 128, 128, 128, 128);
            return;
        }
        LivingEntity le = entityFor(e.entity());
        if (le == null) {
            tdrawC(ps, "[SEM FOTO]", px + size / 2F, py + size / 2F - 4, DIM);
            return;
        }
        try {
            float h = Math.max(0.3F, le.getBbHeight());
            float w = Math.max(0.3F, le.getBbWidth());
            int sc = (int) Math.max(4F, Math.min(size * 0.8F / h, size * 0.8F / (w * 1.1F)));
            int cx = px + size / 2;
            int cy = py + size - 6 - detailScroll;
            InventoryScreen.renderEntityInInventory(cx, cy, sc, -30F, -5F, le);
        } catch (Throwable t) {
            entityCache.put(e.entity(), null);
        }
    }

    private void drawBackButton(PoseStack ps) {
        int x0 = sl + 8, y0 = sb - 19, x1 = sl + 68, y1 = sb - 4;
        fill(ps, x0, y0, x1, y1, 0xFF0A0A0A);
        fill(ps, x0, y0, x1, y0 + 1, LINE);
        fill(ps, x0, y1 - 1, x1, y1, LINE);
        fill(ps, x0, y0, x0 + 1, y1, LINE);
        fill(ps, x1 - 1, y0, x1, y1, LINE);
        dr(ps, "< VOLTAR", x0 + 6, y0 + 3, GRAY);
    }

    // ------------------------------------------------------------------ classes de risco

    private void drawClassIcon(PoseStack ps, String name, int x, int y, int size) {
        ResourceLocation icon = new ResourceLocation(SzcCatalog.MODID, "textures/gui/class/" + name.toLowerCase(Locale.ROOT) + ".png");
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.setShaderTexture(0, icon);
        blit(ps, x, y, size, size, 0F, 0F, 128, 128, 128, 128);
    }

    private void renderClasses(PoseStack ps) {
        fill(ps, sl, st, sr, sb, 0xFF000000);
        tdrawC(ps, "CLASSES DE RISCO", (sl + sr) / 2F, st + 6, WHITE);
        fill(ps, sl + 8, st + 20, sr - 8, st + 21, LINE);
        for (int i = 0; i < CLS.length; i++) {
            int ix = sl + 10 + i * 24, iy = st + 26;
            if (i == classSel) {
                fill(ps, ix - 2, iy - 2, ix + 22, iy + 22, 0xFF4A0912);
                fill(ps, ix - 2, iy + 21, ix + 22, iy + 22, RED);
            }
            drawClassIcon(ps, CLS[i], ix, iy, 20);
            tdrawC(ps, String.valueOf(CLS_LEVEL[i]), ix + 10, iy + 24, i == classSel ? WHITE : DIM);
        }
        drawBackButton(ps);

        String k = CLS[classSel];
        String kl = k.toLowerCase(Locale.ROOT);
        int lvl = CLS_LEVEL[classSel];
        int color = classColor(k);
        int top = st + 62, bottom = sb - 24;
        int x0 = sl + 10, right = sr - 8, viewW = right - x0;
        fill(ps, sl + 8, top - 4, sr - 8, top - 3, LINE);
        classScroll = Mth.clamp(classScroll, 0, classMax);
        scissor(sl + 8, top - 2, sr - 6, bottom);
        ps.pushPose();
        ps.translate(0, -classScroll, 0);

        int big = Math.min(44, Math.round(44 * ts()) + 4);
        drawClassIcon(ps, k, x0, top, big);
        int dx = x0 + big + 8;
        int y = top;
        tdraw(ps, k, dx, y, color);
        y += lh();
        tdraw(ps, "NIVEL DE RISCO " + lvl + "/5", dx, y, GRAY);
        y += lh();
        tdraw(ps, RISK[lvl], dx, y, color);
        y += lh();
        riskBar(ps, dx, y, lvl, color);
        y = Math.max(y + 6, top + big) + 6;
        fill(ps, x0, y - 3, right, y - 2, LINE);

        y = label(ps, "DESCRIÇÃO", x0, y);
        y = para(ps, Component.translatable("class.szcatalog." + kl + ".desc"), x0, y, viewW, 0xFFEDEDED) + 3;
        y = label(ps, "CONTENÇÃO", x0, y);
        y = para(ps, Component.translatable("class.szcatalog." + kl + ".contain"), x0, y, viewW, 0xFFEDEDED) + 3;
        y = label(ps, "PROTOCOLO", x0, y);
        y = para(ps, Component.translatable("class.szcatalog." + kl + ".protocol"), x0, y, viewW, 0xFFEDEDED) + 3;
        y = label(ps, "EQUIPE MÍNIMA", x0, y);
        y = para(ps, Component.translatable("class.szcatalog." + kl + ".team"), x0, y, viewW, 0xFFEDEDED) + 3;

        fill(ps, x0, y, right, y + 1, LINE);
        y += 4;
        y = label(ps, "ANOMALIAS REGISTRADAS", x0, y);
        boolean any = false;
        for (OpenCatalogPacket.Entry e : entries) {
            if (!e.classification().equalsIgnoreCase(k)) continue;
            any = true;
            boolean known = e.stage() >= 2;
            fill(ps, x0, y + 1, x0 + 3, y + 1 + Math.round(7 * ts()), known ? color : DIM);
            String nm = known ? Component.translatable(nameKey(e.entity())).getString() : "???";
            tdraw(ps, fit(nm, viewW - 14), x0 + 8, y, known ? WHITE : DIM);
            y += lh();
        }
        if (!any) {
            tdraw(ps, "NENHUM REGISTRO", x0 + 8, y, DIM);
            y += lh();
        }
        ps.popPose();
        classMax = Math.max(0, y - top - (bottom - top) + 4);
        scissor(sl, st, sr, sb);
        if (classScroll > 0) tdraw(ps, "^", right - 6, top - 1, GRAY);
        if (classScroll < classMax) tdraw(ps, "v", right - 6, bottom - 8, GRAY);
    }

    // ------------------------------------------------------------------ catálogo

    private static String codeKey(ResourceLocation id) {
        return "anomaly.szcatalog." + id.getNamespace() + "." + id.getPath() + ".code";
    }

    private static String nameKey(ResourceLocation id) {
        return "anomaly.szcatalog." + id.getNamespace() + "." + id.getPath() + ".name";
    }

    private static String descKey(ResourceLocation id) {
        return "anomaly.szcatalog." + id.getNamespace() + "." + id.getPath() + ".desc";
    }

    private static int classColor(String cls) {
        switch (cls.toUpperCase(Locale.ROOT)) {
            case "ZAYIN": return 0xFF57C7A8;
            case "TETH": return 0xFF4F8FE8;
            case "HE": return 0xFFE8D14F;
            case "WAW": return 0xFFB06AE8;
            case "ALEPH": return 0xFFE8483C;
            case "MALKUTH": return 0xFF21E028;
            case "YESOD": return 0xFFFF7A00;
            case "GEVURAH": return 0xFFFF2A12;
            case "CINZA": return 0xFF198273;
            case "TIFERET": return 0xFF00D4FF;
            case "DAATH": return 0xFFF2FAFF;
            case "REVELADO": return 0xFFBE28AF;
            case "FARSA": return 0xFF7323B9;
            default: return 0xFFFFFFFF;
        }
    }

    private static final int ROW_H = 12;

    private int listX() { return sl + 8; }
    private int listW() { return (int) ((sr - sl) * 0.40F); }
    private int listTop() { return st + 48; }
    private int visibleRows() { return Math.max(1, (sb - st - 48 - 24) / ROW_H); }

    private void refilter() {
        shown.clear();
        String q = query.toLowerCase(Locale.ROOT);
        for (OpenCatalogPacket.Entry e : entries) {
            if (clsFilter > 0 && !e.classification().equalsIgnoreCase(CLS[clsFilter - 1])) continue;
            if (!q.isEmpty()) {
                String hay = "";
                if (e.stage() >= 2) hay += Component.translatable(nameKey(e.entity())).getString();
                if (e.stage() >= 1) hay += " " + Component.translatable(codeKey(e.entity())).getString();
                if (!hay.toLowerCase(Locale.ROOT).contains(q)) continue;
            }
            shown.add(e);
        }
        selected = 0;
        scroll = 0;
        detailScroll = 0;
    }

    private void cycleFilter(int dir) {
        clsFilter = Math.floorMod(clsFilter + dir, CLS.length + 1);
        play(ModSounds.TABLET_CLICK.get());
        refilter();
    }

    private void renderCatalog(PoseStack ps) {
        fill(ps, sl, st, sr, sb, 0xFF000000);
        tdrawC(ps, "CATÁLOGO DE ANOMALIAS", (sl + sr) / 2F, st + 6, WHITE);
        long done = entries.stream().filter(en -> en.stage() >= 2).count();
        String counter = done + "/" + entries.size();
        tdraw(ps, counter, sr - 8 - tw(counter), st + 6, GRAY);
        fill(ps, sl + 8, st + 18, sr - 8, st + 19, LINE);
        drawBackButton(ps);

        {
            int bx = listX(), bw = listW();
            fill(ps, bx, st + 22, bx + bw, st + 33, LINE);
            fill(ps, bx + 1, st + 23, bx + bw - 1, st + 32, 0xFF0A0A0A);
            boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
            if (query.isEmpty()) tdraw(ps, "BUSCAR...", bx + 4, st + 24, DIM);
            else tdraw(ps, fit("> " + query + (blink ? "_" : ""), bw - 8), bx + 4, st + 24, WHITE);
            fill(ps, bx, st + 35, bx + bw, st + 46, LINE);
            fill(ps, bx + 1, st + 36, bx + bw - 1, st + 45, clsFilter == 0 ? 0xFF0A0A0A : 0xFF4A0912);
            String ft = "CLASSE: " + (clsFilter == 0 ? "TODAS" : CLS[clsFilter - 1]);
            tdraw(ps, fit(ft, bw - 8), bx + 4, st + 37, clsFilter == 0 ? GRAY : classColor(CLS[clsFilter - 1]));
        }

        int x = listX(), w = listW();
        for (int i = 0; i < visibleRows(); i++) {
            int idx = scroll + i;
            if (idx >= shown.size()) break;
            OpenCatalogPacket.Entry e = shown.get(idx);
            int y = listTop() + i * ROW_H;
            if (idx == selected) {
                fill(ps, x, y, x + w, y + ROW_H - 1, 0xFF4A0912);
                fill(ps, x, y, x + 2, y + ROW_H - 1, RED);
            }
            String lbl;
            int color;
            if (e.stage() >= 2) {
                lbl = Component.translatable(nameKey(e.entity())).getString();
                color = 0xFFFFFFFF;
            } else if (e.stage() == 1) {
                lbl = Component.translatable(codeKey(e.entity())).getString();
                color = 0xFFB5B8BC;
            } else {
                lbl = ". . .";
                color = DIM;
            }
            int ty = y + Math.round((ROW_H - 8 * ts()) / 2F);
            tdraw(ps, String.format("%03d", idx + 1), x + 4, ty, 0xFF6A6D71);
            int nx = x + 4 + tw("000") + 5;
            tdraw(ps, fit(lbl, w - (nx - x) - 3), nx, ty, color);
        }

        if (shown.isEmpty()) {
            tdraw(ps, Component.translatable("gui.szcatalog.empty").getString(), x + w + 12, listTop(), GRAY);
            return;
        }
        int sel = Mth.clamp(selected, 0, shown.size() - 1);
        if (sel != lastSel) {
            lastSel = sel;
            detailScroll = 0;
        }
        OpenCatalogPacket.Entry e = shown.get(sel);
        int dx = x + w + 10, right = sr - 8, top = st + 26, bottom = sb - 24;
        fill(ps, dx - 5, top - 2, dx - 4, bottom, LINE);
        detailScroll = Mth.clamp(detailScroll, 0, detailMax);
        scissor(dx - 2, top - 1, sr - 2, bottom);
        ps.pushPose();
        ps.translate(0, -detailScroll, 0);

        int viewW = right - dx;
        int photo = Math.min(Math.round(viewW * 0.46F), 88);
        int photoX = right - photo;
        int lw = photoX - 6 - dx;
        int y = top;
        drawPhoto(ps, e, photoX, y, photo);

        boolean known = e.stage() >= 2;
        String code = Component.translatable(codeKey(e.entity())).getString();
        String nm = known ? Component.translatable(nameKey(e.entity())).getString()
                : (e.stage() == 1 ? code : "N\u00c3O REGISTRADO");
        y = para(ps, Component.literal(nm), dx, y, lw, 0xFFFFFFFF) + 2;
        if (known) {
            tdraw(ps, code, dx, y, 0xFF9A9DA1);
            y += lh();
        }
        y = para(ps, Component.literal(e.stage() >= 1 ? "OBSERVAÇÃO NÍVEL " + e.stage() + "/2" : "SEM REGISTRO"), dx, y, lw, GRAY) + 3;

        String cls = e.classification();
        if (e.stage() >= 1) {
            if (cls.isEmpty()) {
                y = para(ps, Component.literal("CLASSIFICAÇÃO RESTRITA"), dx, y, lw, GRAY);
            } else {
                int isz = Math.max(14, Math.round(18 * ts()));
                drawClassIcon(ps, cls, dx, y, isz);
                tdraw(ps, cls, dx + isz + 4, y + (isz - 8 * ts()) / 2F, classColor(cls));
                y += isz + 3;
                int lvl = levelOf(cls);
                tdraw(ps, "RISCO " + lvl + "/5 - " + RISK[lvl], dx, y, classColor(cls));
                y += lh();
                y += riskBar(ps, dx, y, lvl, classColor(cls)) + 4;
            }
        }
        y = Math.max(y, top + photo) + 6;
        fill(ps, dx, y - 3, right, y - 2, LINE);

        if (e.stage() >= 1) {
            y = label(ps, "DESCRIÇÃO", dx, y);
            y = para(ps, Component.translatable(descKey(e.entity())), dx, y, viewW, 0xFFEDEDED) + 3;
            y = label(ps, "HABITAT", dx, y);
            y = para(ps, Component.translatable(descKey(e.entity()).replace(".desc", ".habitat")), dx, y, viewW, 0xFFEDEDED) + 3;
            y = label(ps, "AVISO", dx, y);
            y = para(ps, Component.translatable(descKey(e.entity()).replace(".desc", ".warning")), dx, y, viewW, 0xFFEDEDED) + 3;
            if (!cls.isEmpty()) {
                String k = cls.toLowerCase(Locale.ROOT);
                y = label(ps, "CONTENÇÃO", dx, y);
                y = para(ps, Component.translatable("class.szcatalog." + k + ".contain"), dx, y, viewW, 0xFFEDEDED) + 3;
                y = label(ps, "PROTOCOLO", dx, y);
                y = para(ps, Component.translatable("class.szcatalog." + k + ".protocol"), dx, y, viewW, 0xFFEDEDED) + 3;
                y = label(ps, "EQUIPE MÍNIMA", dx, y);
                y = para(ps, Component.translatable("class.szcatalog." + k + ".team"), dx, y, viewW, 0xFFEDEDED) + 3;
            }
        } else {
            y = para(ps, Component.translatable("gui.szcatalog.no_data"), dx, y, viewW, DIM);
        }
        ps.popPose();
        detailMax = Math.max(0, y - top - (bottom - top) + 4);
        scissor(sl, st, sr, sb);
        if (detailScroll > 0) tdraw(ps, "^", right - 6, top - 1, GRAY);
        if (detailScroll < detailMax) tdraw(ps, "v", right - 6, bottom - 8, GRAY);
    }

    // ------------------------------------------------------------------ entrada

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (view == View.CATALOG) {
            if (keyCode == 256 && !query.isEmpty()) { query = ""; refilter(); return true; }
            if (keyCode == 259 && !query.isEmpty()) { query = query.substring(0, query.length() - 1); refilter(); return true; }
            if (keyCode == 258) { cycleFilter(1); return true; }
        }
        if (keyCode == 256) {                       // ESC
            if (view == View.CATALOG || view == View.CLASSES) {
                play(ModSounds.TABLET_CLICK.get());
                setView(View.HOME);
            } else {
                this.onClose();
            }
            return true;
        }
        if (view == View.HOME || view == View.WELCOME) {
            if (keyCode == 49 || keyCode == 321) {  // 1
                play(ModSounds.TABLET_CLICK.get());
                setView(View.CATALOG);
                return true;
            }
            if (keyCode == 50 || keyCode == 322) {  // 2
                play(ModSounds.TABLET_CLICK.get());
                setView(View.CLASSES);
                return true;
            }
            if (keyCode == 51 || keyCode == 323) {  // 3
                this.onClose();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (view == View.CATALOG && System.currentTimeMillis() - viewSince > 150 && c >= 32 && c != 127 && query.length() < 20) {
            query += c;
            refilter();
            return true;
        }
        return super.charTyped(c, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (view == View.WELCOME) {
            play(ModSounds.TABLET_CLICK.get());
            setView(View.HOME);
            return true;
        }
        if (view == View.HOME) {
            for (int i = 0; i < 3; i++) {
                int x0 = sl + 24, x1 = sr - 24, y0 = st + 36 + i * 26, y1 = y0 + 20;
                if (mx >= x0 && mx < x1 && my >= y0 && my < y1) {
                    if (i == 0) { play(ModSounds.TABLET_CLICK.get()); setView(View.CATALOG); }
                    else if (i == 1) { play(ModSounds.TABLET_CLICK.get()); setView(View.CLASSES); }
                    else this.onClose();
                    return true;
                }
            }
        }
        if ((view == View.CLASSES || view == View.CATALOG)
                && mx >= sl + 8 && mx < sl + 68 && my >= sb - 19 && my < sb - 4) {
            play(ModSounds.TABLET_CLICK.get());
            setView(View.HOME);
            return true;
        }
        if (view == View.CLASSES) {
            for (int i = 0; i < CLS.length; i++) {
                int ix = sl + 10 + i * 24, iy = st + 26;
                if (mx >= ix && mx < ix + 20 && my >= iy && my < iy + 20) {
                    classSel = i;
                    classScroll = 0;
                    play(ModSounds.TABLET_CLICK.get());
                    return true;
                }
            }
        }
        if (view == View.CATALOG) {
            int x = listX();
            if (mx >= x && mx < x + listW() && my >= st + 35 && my < st + 46) {
                cycleFilter(button == 1 ? -1 : 1);
                return true;
            }
            if (mx >= x && mx < x + listW() && my >= listTop() && my < listTop() + visibleRows() * ROW_H) {
                int idx = scroll + (int) ((my - listTop()) / ROW_H);
                if (idx >= 0 && idx < shown.size()) {
                    selected = idx;
                    detailScroll = 0;
                    play(ModSounds.TABLET_CLICK.get());
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (view == View.CATALOG) {
            if (mx >= listX() + listW() + 5) {
                detailScroll = Mth.clamp(detailScroll - (int) Math.signum(delta) * 14, 0, detailMax);
            } else {
                int max = Math.max(0, shown.size() - visibleRows());
                scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, max);
            }
            return true;
        }
        if (view == View.CLASSES) {
            classScroll = Mth.clamp(classScroll - (int) Math.signum(delta) * 14, 0, classMax);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }
}
