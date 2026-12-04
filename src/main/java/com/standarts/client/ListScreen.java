package com.standarts.client;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Generic scrollable pick-one menu (used for Game Items and Insert Coin). */
public class ListScreen extends Screen {
    private static final int ROWS = 6;
    private final String[] labels;
    private final IntConsumer pick;
    private int offset = 0;

    public ListScreen(String title, String[] labels, IntConsumer pick) {
        super(Component.literal(title));
        this.labels = labels;
        this.pick = pick;
    }

    @Override
    protected void init() {
        int w = 280, x = (this.width - w) / 2, y = this.height / 2 - 70;
        addRenderableWidget(Button.builder(Component.literal("-- " + this.title.getString() + " (scroll) --"), b -> { })
                .bounds(x, y - 26, w, 20).build()).active = false;
        for (int i = 0; i < ROWS && offset + i < labels.length; i++) {
            final int idx = offset + i;
            addRenderableWidget(Button.builder(Component.literal(labels[idx]), b -> { pick.accept(idx); onClose(); })
                    .bounds(x, y + i * 24, w, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(x, y + ROWS * 24 + 4, w, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int max = Math.max(0, labels.length - ROWS);
        int next = Math.max(0, Math.min(max, offset - (int) Math.signum(sy)));
        if (next != offset) { offset = next; clearWidgets(); init(); }
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
