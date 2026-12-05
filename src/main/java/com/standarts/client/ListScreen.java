package com.standarts.client;

import com.standarts.modes.GameItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Pick-one list menu with icon cards. Used for Game Items and Insert Coin. */
public class ListScreen extends Screen {
    public record Entry(String title, String sub, int accent, String icon) { }

    private static final int CARD_H = 46, GAP = 6;
    private final String titleTex;
    private final List<Entry> entries;
    private final IntConsumer pick;
    private int x0, y0, w, backY;

    public ListScreen(String titleTex, List<Entry> entries, IntConsumer pick) {
        super(Component.literal("Menu"));
        this.titleTex = titleTex; this.entries = entries; this.pick = pick;
    }

    private static int rarityColor(String r) {
        return switch (r) { case "Uncommon" -> UiKit.LIME; case "Rare" -> UiKit.CYAN; case "Legendary" -> UiKit.GOLD; default -> UiKit.GREY; };
    }

    /** Game Items for the given game mode (1 Sonic, 2 Mario, 3 Saitama). */
    public static ListScreen items(int mode, IntConsumer pick) {
        List<Entry> out = new ArrayList<>();
        String icon = mode == 1 ? "icon_ring" : mode == 2 ? "icon_mushroom" : "icon_fist";
        for (GameItems.Item it : GameItems.ITEMS[mode])
            out.add(new Entry(it.name(), it.rarity() + "  |  -" + it.cost() + " food  |  " + (it.cd() / 20) + "s cooldown",
                    rarityColor(it.rarity()), it.rarity().equals("Legendary") ? "icon_star" : icon));
        return new ListScreen("title_items", out, pick);
    }

    /** Insert Coin: choose the game for the 10-block zone. */
    public static ListScreen coin(IntConsumer pick) {
        String[] icons = {"icon_ring", "icon_mushroom", "icon_fist", "icon_tetris", "icon_sword"};
        int[] cols = {0xFF2D7DFF, 0xFFE52521, 0xFFFFD700, 0xFFAA00FF, 0xFF39FF14};
        List<Entry> out = new ArrayList<>();
        for (int i = 0; i < GameItems.COIN_GAMES.length; i++) out.add(new Entry(GameItems.COIN_GAMES[i], "15 second zone  |  -8 food  |  5 min cooldown", cols[i], icons[i]));
        return new ListScreen("title_coin", out, pick);
    }

    private void hit(int x, int y, int ww, int hh, Runnable r) {
        Button b = Button.builder(Component.empty(), btn -> r.run()).bounds(x, y, ww, hh).build();
        b.setAlpha(0f);
        addRenderableWidget(b);
    }

    @Override
    protected void init() {
        w = Math.min(this.width - 24, 380);
        x0 = (this.width - w) / 2; y0 = 84;
        for (int i = 0; i < entries.size(); i++) { final int idx = i; hit(x0, y0 + i * (CARD_H + GAP), w, CARD_H, () -> { pick.accept(idx); onClose(); }); }
        backY = y0 + entries.size() * (CARD_H + GAP) + 4;
        hit(x0, backY, 90, 20, this::onClose);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        super.extractRenderState(g, mx, my, dt);
        UiKit.backdrop(g, this.width, this.height);
        UiKit.banner(g, UiKit.tex(titleTex), this.width, 4);
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int y = y0 + i * (CARD_H + GAP);
            UiKit.card(g, x0, y, w, CARD_H, e.accent(), UiKit.inside(mx, my, x0, y, w, CARD_H), false, false);
            UiKit.img(g, UiKit.tex(e.icon()), x0 + 10, y + 7, 32, 32, 32);
            UiKit.txt(g, this.font, e.title(), x0 + 52, y + 12, UiKit.WHITE);
            UiKit.txt(g, this.font, e.sub(), x0 + 52, y + 26, e.accent());
        }
        UiKit.button(g, this.font, "BACK", x0, backY, 90, 20, UiKit.CYAN, UiKit.inside(mx, my, x0, backY, 90, 20), true);
    }

    @Override public boolean isPauseScreen() { return false; }
}
