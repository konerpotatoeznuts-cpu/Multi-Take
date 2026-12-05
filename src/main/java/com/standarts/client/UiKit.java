package com.standarts.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Shared look for all Stand Arts menus: neon arcade / cyber-retro. Everything is drawn with fills, text and our own PNGs. */
final class UiKit {
    static final int ORANGE = 0xFFFF8C1A, CYAN = 0xFF00E5FF, MAGENTA = 0xFFFF2BD6, LIME = 0xFF39FF14,
            GOLD = 0xFFFFD700, GREY = 0xFF9A9AA6, WHITE = 0xFFFFFFFF, DIM = 0xFF6E6E7A;

    static Identifier tex(String name) { return Identifier.fromNamespaceAndPath("standarts", "textures/gui/" + name + ".png"); }
    static int a(int color, int alpha) { return (alpha << 24) | (color & 0xFFFFFF); }

    /** Draws a square texture scaled to w x h. */
    static void img(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, int texSize) {
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, texSize, texSize, texSize, texSize);
    }

    /** The 512x128 title banners. */
    static void banner(GuiGraphicsExtractor g, Identifier id, int screenW, int y) {
        int bw = Math.min((int) (screenW * 0.7f), 340), bh = bw / 4;
        g.blit(RenderPipelines.GUI_TEXTURED, id, (screenW - bw) / 2, y, 0f, 0f, bw, bh, 512, 128, 512, 128);
    }

    static void txt(GuiGraphicsExtractor g, Font f, String s, int x, int y, int color) { g.text(f, s, x, y, color, true); }

    static void centered(GuiGraphicsExtractor g, Font f, String s, int cx, int y, int color) {
        g.text(f, s, cx - f.width(s) / 2, y, color, true);
    }

    static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c); g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c); g.fill(x + w - 1, y, x + w, y + h, c);
    }

    static void brackets(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        int L = 8;
        g.fill(x - 1, y - 1, x + L, y + 1, c); g.fill(x - 1, y - 1, x + 1, y + L, c);
        g.fill(x + w - L, y - 1, x + w + 1, y + 1, c); g.fill(x + w - 1, y - 1, x + w + 1, y + L, c);
        g.fill(x - 1, y + h - 1, x + L, y + h + 1, c); g.fill(x - 1, y + h - L, x + 1, y + h + 1, c);
        g.fill(x + w - L, y + h - 1, x + w + 1, y + h + 1, c); g.fill(x + w - 1, y + h - L, x + w + 1, y + h + 1, c);
    }

    /** Dark glass panel with a neon frame and corner brackets. */
    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent) {
        g.fill(x, y, x + w, y + h, 0xE8101018);
        g.fill(x, y, x + w, y + 2, a(accent, 0xCC));
        outline(g, x, y, w, h, a(accent, 0x88));
        brackets(g, x, y, w, h, accent);
    }

    /** Selectable card: accent bar, hover glow + shimmer, selected / locked states. */
    static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent, boolean hover, boolean selected, boolean locked) {
        int col = locked ? GREY : accent;
        g.fill(x, y, x + w, y + h, locked ? 0xE0101016 : 0xF0141420);
        g.fill(x, y, x + 4, y + h, a(col, locked ? 0x55 : 0xFF));
        outline(g, x, y, w, h, hover && !locked ? col : a(col, locked ? 0x33 : 0x88));
        if (hover && !locked) {
            outline(g, x - 1, y - 1, w + 2, h + 2, a(col, 0x55));
            int sx = x + (int) ((System.currentTimeMillis() / 6) % (w + 40)) - 20;
            int x1 = Math.max(x + 1, sx), x2 = Math.min(x + w - 1, sx + 14);
            if (x2 > x1) g.fill(x1, y + 1, x2, y + h - 1, a(col, 0x28));
        }
        if (selected) { outline(g, x + 2, y + 2, w - 4, h - 4, a(LIME, 0xAA)); }
    }

    /** Neon button (drawn by us; a transparent Button sits on top for the click). */
    static void button(GuiGraphicsExtractor g, Font f, String label, int x, int y, int w, int h, int accent, boolean hover, boolean enabled) {
        int c = enabled ? accent : GREY;
        g.fill(x, y, x + w, y + h, hover && enabled ? a(c, 0x55) : 0xF0101018);
        outline(g, x, y, w, h, hover && enabled ? c : a(c, enabled ? 0xAA : 0x44));
        centered(g, f, label, x + w / 2, y + (h - 8) / 2, enabled ? WHITE : DIM);
    }

    /** Animated dark backdrop: perspective-ish grid, scanlines and a sweeping line. */
    static void backdrop(GuiGraphicsExtractor g, int w, int h) {
        long t = System.currentTimeMillis();
        g.fill(0, 0, w, h, 0xC0050509);
        int off = (int) ((t / 40) % 24);
        for (int y = h / 2 + off; y < h; y += 24) g.fill(0, y, w, y + 1, a(CYAN, 0x26));
        for (int x = (w % 48) / 2; x < w; x += 48) g.fill(x, h / 2, x + 1, h, a(CYAN, 0x16));
        for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, 0x16000000);
        int sy = (int) ((t / 12) % (h + 40)) - 20;
        g.fill(0, sy, w, sy + 2, a(CYAN, 0x30));
        g.fill(0, 0, w, 2, a(ORANGE, 0xCC));
        g.fill(0, h - 2, w, h, a(ORANGE, 0xCC));
    }

    static List<String> wrap(Font f, String text, int px) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (f.width(test) > px && line.length() > 0) { out.add(line.toString()); line.setLength(0); line.append(word); }
            else { line.setLength(0); line.append(test); }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    static boolean inside(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
}
