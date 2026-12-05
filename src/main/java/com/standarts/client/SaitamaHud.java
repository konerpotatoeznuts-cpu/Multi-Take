package com.standarts.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Replaces the vanilla hotbar with the 4 Saitama moves (or the 4 awakening ultimates) and shows the ultimate bar. */
public final class SaitamaHud {
    private static final String[] BASE = {"Normal Punch", "Consec. Punches", "Shove", "Uppercut"};
    private static final String[] ULTS = {"Death Counter", "Table Flip", "Serious Punch", "Omni-Dir Punch"};

    public static void register() {
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (g, dt) -> {
            if (StandArtsClient.mode != 3) original.extractRenderState(g, dt);
            else draw(g);
        });
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        String[] names = StandArtsClient.awakened ? ULTS : BASE;
        int accent = StandArtsClient.awakened ? 0xFFFF2020 : 0xFFFF8C1A;
        int bw = 104, gap = 4, total = 4 * bw + 3 * gap;
        int x0 = (g.guiWidth() - total) / 2, y = g.guiHeight() - 30;
        for (int i = 0; i < 4; i++) {
            int x = x0 + i * (bw + gap);
            g.fill(x, y, x + bw, y + 22, 0xAA000000);
            g.fill(x, y, x + bw, y + 2, accent);
            String label = (i + 1) + "  " + names[i];
            g.text(mc.font, label, x + bw / 2 - mc.font.width(label) / 2, y + 8, 0xFFFFFFFF, false);
            int rem = StandArtsClient.awakened ? 0 : Cutscene.cooldown(i);
            if (rem > 0) { // cooldown overlay with seconds left
                g.fill(x, y, x + bw, y + 22, 0xCC000000);
                String cdText = String.format("%.1f", rem / 20f);
                g.text(mc.font, cdText, x + bw / 2 - mc.font.width(cdText) / 2, y + 8, 0xFFFFB0B0, false);
            }
        }
        int dfb = Cutscene.cooldown(4), dsd = Cutscene.cooldown(5);
        String dashTxt = "DASH " + (dfb > 0 ? String.format("%.1fs", dfb / 20f) : "ready") + "    SIDE " + (dsd > 0 ? String.format("%.1fs", dsd / 20f) : "ready")
                + "    F = block";
        g.text(mc.font, dashTxt, x0, y - 20, 0xFFC9C9D4, false);
        // ultimate bar (press R when full)
        int by = y - 8;
        g.fill(x0, by, x0 + total, by + 5, 0xAA000000);
        g.fill(x0, by, x0 + total * Math.min(100, StandArtsClient.ult) / 100, by + 5, StandArtsClient.ult >= 100 ? 0xFFFF2020 : 0xFFFF8C1A);
    }
}
