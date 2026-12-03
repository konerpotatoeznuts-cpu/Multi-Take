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

    private static void draw(GuiGraphicsExtractor g) {
        int w = g.guiWidth(), h = g.guiHeight();
        if (flash > 0) g.fill(0, 0, w, h, ((int) (255f * flash / 6f) << 24) | 0xFFFFFF);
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
