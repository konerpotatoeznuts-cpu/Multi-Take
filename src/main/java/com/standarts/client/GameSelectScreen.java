package com.standarts.client;

import com.standarts.modes.GameMode;
import com.standarts.net.ActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Scrollable menu to pick which game's mechanics to copy. Add games by extending the GameMode enum. */
public class GameSelectScreen extends Screen {
    private static final int VISIBLE = 4;
    private int offset = 0;

    public GameSelectScreen() { super(Component.literal("Choose a game")); }

    @Override
    protected void init() {
        GameMode[] all = GameMode.values();
        int w = 220, x = (this.width - w) / 2, y = this.height / 2 - 50;
        addRenderableWidget(Button.builder(Component.literal("-- Choose a game (scroll) --"), b -> { })
                .bounds(x, y - 26, w, 20).build()).active = false;
        for (int i = 0; i < VISIBLE && offset + i < all.length; i++) {
            final int idx = offset + i;
            addRenderableWidget(Button.builder(Component.literal(all[idx].display), b -> {
                ClientPlayNetworking.send(new ActionPayload(ActionPayload.SELECT_GAME, idx));
                onClose();
            }).bounds(x, y + i * 24, w, 20).build());
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int max = Math.max(0, GameMode.values().length - VISIBLE);
        int next = Math.max(0, Math.min(max, offset - (int) Math.signum(sy)));
        if (next != offset) { offset = next; clearWidgets(); init(); }
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
