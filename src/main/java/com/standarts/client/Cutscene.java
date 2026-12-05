package com.standarts.client;

import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Screen effects: Death Counter cutscene (red brush kanji, then a fist with speed lines), Omni-Directional fist swarm,
 * white flash, and camera shake. Art is in assets/standarts/textures/gui/ (death.png, cut_fist.png, speedlines.png).
 * All drawing is in draw()/tex(), the one place to adjust if Minecraft's GUI blit API changes.
 */
public final class Cutscene {
    private static final Identifier DEATH = id("textures/gui/death.png"), FIST = id("textures/gui/cut_fist.png"), LINES = id("textures/gui/speedlines.png");
    private static final Random RNG = new Random();
    private static int kind = 0, age = 0, flash = 0, shake = 0, shakeLen = 1, shakeAmp = 0;
    private static int signal = -1, banner = -1, bannerAge = 0;
    private static final int[] cd = new int[6]; // cooldown ticks: 0-3 moves, 4 dash fwd/back, 5 side dash
    private static int lines;
    private static final Identifier[] BANNERS = {id("textures/gui/banner_coin.png"), id("textures/gui/banner_start.png"), id("textures/gui/banner_over.png"), id("textures/gui/banner_win.png")};
    private static float offY, offX;

    private static Identifier id(String p) { return Identifier.fromNamespaceAndPath("standarts", p); }
    private static int len() { return kind == 1 ? 56 : 70; }

    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("standarts", "cutscene"), (g, dt) -> draw(g));
    }

    public static void handle(int k, int arg) {
        switch (k) {
            case 1, 2 -> { kind = k; age = 0; }
            case 3 -> { shakeAmp = Math.max(shakeAmp, arg); shakeLen = 6 + arg; shake = shakeLen; }
            case 4 -> flash = 6;
            case 5 -> signal = arg;
            case 6 -> { banner = arg; bannerAge = 0; }
            case 9 -> { int slot = arg / 100000; if (slot >= 0 && slot < cd.length) cd[slot] = arg % 100000; }
            case 11 -> lines = 18;
            default -> { }
        }
    }

    public static void tick(Minecraft mc) {
        if (kind != 0) {
            age++;
            if (kind == 1 && age == 30) flash = 6;
            if (kind == 2 && age == len() - 8) flash = 6;
            if (age > len()) kind = 0;
        }
        if (flash > 0) flash--;
        if (banner >= 0 && ++bannerAge > 70) banner = -1;
        for (int i = 0; i < cd.length; i++) if (cd[i] > 0) cd[i]--;
        if (lines > 0) lines--;
        float dy = 0, dx = 0;
        if (shake > 0) {
            float a = shakeAmp * 0.12f * (shake / (float) Math.max(1, shakeLen));
            dy = (RNG.nextFloat() - 0.5f) * 2 * a; dx = (RNG.nextFloat() - 0.5f) * 2 * a;
            if (--shake == 0) shakeAmp = 0;
        }
        Player pl = mc.player;
        if (pl != null) { // apply this tick's jitter and undo last tick's
            pl.setYRot(pl.getYRot() - offY + dy);
            pl.setXRot(pl.getXRot() - offX + dx);
        }
        offY = dy; offX = dx;
    }

    private static void tex(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, 512, 512, 512, 512);
    }

    public static int cooldown(int slot) { return slot >= 0 && slot < cd.length ? cd[slot] : 0; }

    /** Retro banners (INSERT COIN, GAME START...) and the signal meter. */
    private static void drawOverlay(GuiGraphicsExtractor g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (lines > 0 && lines % 2 == 0) g.blit(RenderPipelines.GUI_TEXTURED, LINES, 0, 0, 0f, 0f, w, h, 512, 512, 512, 512); // manga speed lines
        if (banner >= 0 && banner < BANNERS.length) {
            float k = Math.min(1f, Math.min(bannerAge / 6f, (70 - bannerAge) / 10f));
            if (k > 0.05f && bannerAge % 6 != 5) { // tiny flicker for the arcade feel
                int bw = (int) (w * 0.6f * (0.8f + 0.2f * k)), bh = bw / 4;
                g.blit(RenderPipelines.GUI_TEXTURED, BANNERS[banner], (w - bw) / 2, (int) (h * 0.16f), 0f, 0f, bw, bh, 512, 128, 512, 128);
            }
        }
        if (StandArtsClient.summoned && signal >= 0) {
            int x = 8, y = 20, seg = signal / 10;
            int col = signal > 60 ? 0xFF39FF14 : (signal > 30 ? 0xFFFFD700 : 0xFFFF2020);
            g.text(mc.font, "SIGNAL", x, y - 10, 0xFFFFFFFF, false);
            for (int i = 0; i < 10; i++) g.fill(x + i * 7, y, x + i * 7 + 5, y + 6, i < seg ? col : 0x66000000);
        }
    }

    private static void draw(GuiGraphicsExtractor g) {
        int w = g.guiWidth(), h = g.guiHeight();
        if (flash > 0) g.fill(0, 0, w, h, ((int) (255f * flash / 6f) << 24) | 0xFFFFFF);
        drawOverlay(g, w, h);
        if (kind == 0) return;
        int len = len();
        float fade = Math.min(1f, Math.min(age / 4f, (len - age) / 6f));
        int a = (int) (255 * Math.max(0f, fade));
        g.fill(0, 0, w, h, a << 24);
        if (a < 60) return;
        if (kind == 1) {
            if (age < 30) { // brush kanji pops in
                float pop = 1.25f - 0.25f * Math.min(1f, age / 6f);
                int sz = (int) (h * 0.8f * pop);
                tex(g, DEATH, (w - sz) / 2, (h - sz) / 2, sz, sz);
            } else {       // fist punches in with speed lines
                tex(g, LINES, 0, 0, w, h);
                int sz = (int) (h * (0.7f + 0.02f * (age - 30)));
                tex(g, FIST, (w - sz) / 2, (h - sz) / 2 + (int) (h * 0.05f), sz, sz);
            }
        } else {           // Omni-Directional: speed lines + a swarm of fists
            tex(g, LINES, 0, 0, w, h);
            for (int i = 0; i < 12; i++) {
                float grow = (age * 0.02f + i * 0.07f) % 1.0f;
                int sz = (int) (h * (0.2f + 0.55f * grow));
                int x = (int) (((i * 379) % 100) / 100f * w) - sz / 2, y = (int) (((i * 613) % 100) / 100f * h) - sz / 2;
                tex(g, FIST, x, y, sz, sz);
            }
        }
    }
}
