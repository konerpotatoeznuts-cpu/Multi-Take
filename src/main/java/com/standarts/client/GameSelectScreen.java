package com.standarts.client;

import com.standarts.net.ActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Digital World: The Game. Pick which game's rules to copy (card per game, neon arcade look). */
public class GameSelectScreen extends Screen {
    // index = GameMode ordinal: 1 Sonic, 2 Mario, 3 Saitama
    private static final String[] NAMES = {"", "SONIC", "MARIO", "SAITAMA"};
    private static final String[] SUBS = {"", "Generations-style", "Super Mario 64", "Strongest Battlegrounds"};
    private static final String[][] LINES = {{},
        {"Boost, homing attack,", "rings, drift, stomp,", "light speed dash"},
        {"Triple jump, long jump,", "wall kick, ground pound,", "dive, power meter, caps"},
        {"4-hit M1, dash, 4 moves,", "finishers, wall combo,", "Serious Mode ultimates"}};
    private static final int[] COLORS = {0, 0xFF2D7DFF, 0xFFE52521, 0xFFFFD700};
    private static final String[] ICONS = {"", "icon_ring", "icon_mushroom", "icon_fist"};
    private int cw, ch, x0, y0, backX, backY, noneX;

    public GameSelectScreen() { super(Component.literal("Select Game")); }

    private void hit(int x, int y, int w, int h, Runnable r) {
        Button b = Button.builder(Component.empty(), btn -> r.run()).bounds(x, y, w, h).build();
        b.setAlpha(0f);
        addRenderableWidget(b);
    }

    private void pick(int idx) {
        ClientPlayNetworking.send(new ActionPayload(ActionPayload.SELECT_GAME, idx));
        onClose();
    }

    @Override
    protected void init() {
        int total = Math.min(this.width - 24, 520);
        cw = (total - 20) / 3; ch = 170;
        x0 = (this.width - total) / 2; y0 = 92;
        for (int i = 1; i <= 3; i++) { final int idx = i; hit(x0 + (i - 1) * (cw + 10), y0, cw, ch, () -> pick(idx)); }
        backY = y0 + ch + 12; backX = x0; noneX = x0 + total - 130;
        hit(backX, backY, 90, 20, this::onClose);
        hit(noneX, backY, 130, 20, () -> pick(0));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        super.extractRenderState(g, mx, my, dt);
        UiKit.backdrop(g, this.width, this.height);
        UiKit.banner(g, UiKit.tex("title_game"), this.width, 4);
        UiKit.centered(g, this.font, "Digital World overwrites the rules with a game you know", this.width / 2, 78, UiKit.GREY);
        for (int i = 1; i <= 3; i++) {
            int x = x0 + (i - 1) * (cw + 10);
            boolean hover = UiKit.inside(mx, my, x, y0, cw, ch);
            UiKit.card(g, x, y0, cw, ch, COLORS[i], hover, StandArtsClient.mode == i, false);
            UiKit.img(g, UiKit.tex(ICONS[i]), x + cw / 2 - 28, y0 + 12, 56, 56, 32);
            UiKit.centered(g, this.font, NAMES[i], x + cw / 2, y0 + 76, UiKit.WHITE);
            UiKit.centered(g, this.font, SUBS[i], x + cw / 2, y0 + 88, COLORS[i]);
            int ly = y0 + 106;
            for (String l : LINES[i]) { UiKit.centered(g, this.font, l, x + cw / 2, ly, 0xFFC9C9D4); ly += 11; }
            if (StandArtsClient.mode == i) UiKit.centered(g, this.font, "ACTIVE", x + cw / 2, y0 + ch - 12, UiKit.LIME);
        }
        UiKit.button(g, this.font, "BACK", backX, backY, 90, 20, UiKit.CYAN, UiKit.inside(mx, my, backX, backY, 90, 20), true);
        UiKit.button(g, this.font, "NO GAME (reset)", noneX, backY, 130, 20, UiKit.MAGENTA, UiKit.inside(mx, my, noneX, backY, 130, 20), StandArtsClient.mode != 0);
    }

    @Override public boolean isPauseScreen() { return false; }
}
