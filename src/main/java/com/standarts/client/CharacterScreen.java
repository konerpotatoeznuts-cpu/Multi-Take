package com.standarts.client;

import com.standarts.character.CharacterDef;
import com.standarts.character.Characters;
import com.standarts.net.ActionPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Character select: cards on the left, a detail panel on the right with portrait, stats and abilities.
 * Everything is drawn by us (UiKit); transparent buttons sit on top to catch the clicks.
 */
public class CharacterScreen extends Screen {
    private static final int CARD_H = 42, GAP = 6, PANEL_H = 250;
    private int focus;
    private int listX, listY, listW, panelX, panelW, selX, selY, selW, backX, backY;

    public CharacterScreen(CharacterDef initial) {
        super(Component.literal("Characters"));
        this.focus = initial != null ? Math.max(0, Characters.indexOf(initial.id())) : Math.max(0, StandArtsClient.characterIdx);
    }

    private void hit(int x, int y, int w, int h, Runnable r) {
        Button b = Button.builder(Component.empty(), btn -> r.run()).bounds(x, y, w, h).build();
        b.setAlpha(0f); // invisible: we draw the visuals ourselves
        addRenderableWidget(b);
    }

    @Override
    protected void init() {
        int total = Math.min(this.width - 24, 540), left = (this.width - total) / 2;
        listX = left; listY = 86; listW = total * 38 / 100;
        panelX = left + listW + 10; panelW = total - listW - 10;
        for (int i = 0; i < Characters.ALL.size(); i++) { final int idx = i; hit(listX, listY + i * (CARD_H + GAP), listW, CARD_H, () -> focus = idx); }
        selW = Math.min(190, panelW - 20); selX = panelX + panelW - selW - 10; selY = listY + PANEL_H - 30;
        hit(selX, selY, selW, 22, this::choose);
        backX = left; backY = listY + PANEL_H + 10;
        hit(backX, backY, 90, 20, this::onClose);
    }

    private void choose() {
        CharacterDef c = Characters.ALL.get(focus);
        if (!c.ready() || focus == StandArtsClient.characterIdx) return;
        ClientPlayNetworking.send(new ActionPayload(ActionPayload.CHARACTER, focus));
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        super.extractRenderState(g, mx, my, dt);
        UiKit.backdrop(g, this.width, this.height);
        UiKit.banner(g, UiKit.tex("title_character"), this.width, 4);

        // ---- cards ----
        for (int i = 0; i < Characters.ALL.size(); i++) {
            CharacterDef c = Characters.ALL.get(i);
            int y = listY + i * (CARD_H + GAP);
            boolean hover = UiKit.inside(mx, my, listX, y, listW, CARD_H);
            UiKit.card(g, listX, y, listW, CARD_H, 0xFF000000 | c.color(), hover || i == focus, i == StandArtsClient.characterIdx, !c.ready());
            if (c.ready()) UiKit.img(g, UiKit.tex("portrait_" + c.id()), listX + 8, y + 5, 32, 32, 64);
            else UiKit.txt(g, this.font, "?", listX + 21, y + 17, UiKit.GREY);
            UiKit.txt(g, this.font, c.name(), listX + 46, y + 9, c.ready() ? UiKit.WHITE : UiKit.DIM);
            UiKit.txt(g, this.font, c.ready() ? c.user() : "coming soon", listX + 46, y + 22, c.ready() ? UiKit.GREY : UiKit.DIM);
            if (i == StandArtsClient.characterIdx) UiKit.txt(g, this.font, "ACTIVE", listX + listW - 44, y + 9, UiKit.LIME);
        }

        // ---- detail panel ----
        CharacterDef c = Characters.ALL.get(Math.min(focus, Characters.ALL.size() - 1));
        int accent = 0xFF000000 | c.color();
        UiKit.panel(g, panelX, listY, panelW, PANEL_H, accent);
        int tx = panelX + 12, ty = listY + 10;
        if (c.ready()) UiKit.img(g, UiKit.tex("portrait_" + c.id()), panelX + panelW - 74, listY + 8, 64, 64, 64);
        UiKit.txt(g, this.font, c.name(), tx, ty, accent); ty += 14;
        UiKit.txt(g, this.font, "Stand: " + c.standName(), tx, ty, UiKit.CYAN); ty += 12;
        UiKit.txt(g, this.font, "User: " + c.user(), tx, ty, UiKit.WHITE); ty += 12;
        UiKit.txt(g, this.font, "Type: " + c.type(), tx, ty, UiKit.GREY); ty += 22;
        int textW = panelW - 24;
        for (String l : UiKit.wrap(this.font, c.blurb(), textW)) { UiKit.txt(g, this.font, l, tx, ty, 0xFFD8D8E0); ty += 11; }
        ty += 6;
        if (c.abilities().length > 0) {
            UiKit.txt(g, this.font, "ABILITIES", tx, ty, UiKit.LIME); ty += 12;
            for (String a : c.abilities()) {
                List<String> ls = UiKit.wrap(this.font, a, textW - 10);
                for (int k = 0; k < ls.size(); k++) { UiKit.txt(g, this.font, (k == 0 ? "> " : "  ") + ls.get(k), tx, ty, 0xFFC9C9D4); ty += 11; }
            }
        }

        // ---- buttons ----
        boolean active = focus == StandArtsClient.characterIdx;
        String label = !c.ready() ? "COMING SOON" : (active ? "SELECTED" : "SELECT");
        UiKit.button(g, this.font, label, selX, selY, selW, 22, accent, UiKit.inside(mx, my, selX, selY, selW, 22), c.ready() && !active);
        UiKit.button(g, this.font, "BACK", backX, backY, 90, 20, UiKit.CYAN, UiKit.inside(mx, my, backX, backY, 90, 20), true);
    }

    @Override public boolean isPauseScreen() { return false; }
}
