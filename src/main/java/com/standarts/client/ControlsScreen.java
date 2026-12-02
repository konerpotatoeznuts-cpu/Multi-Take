package com.standarts.client;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Rebind screen. Click a row, then press the key (hold Shift/Ctrl/Alt first for combos like Shift+2). */
public class ControlsScreen extends Screen {
    private static final int ROWS = 8;
    private int offset = 0;
    private Act listening = null;
    private final Set<Integer> prevDown = new HashSet<>();

    public ControlsScreen() { super(Component.literal("Stand Arts Controls")); }

    @Override
    protected void init() {
        Act[] acts = Act.values();
        int w = 320, x = (this.width - w) / 2, y = 30;
        addRenderableWidget(Button.builder(Component.literal("-- Stand Arts Controls (scroll for more) --"), b -> { })
                .bounds(x, 6, w, 20).build()).active = false;
        for (int i = 0; i < ROWS && offset + i < acts.length; i++) {
            final Act a = acts[offset + i];
            String label = (listening == a) ? "> press keys (Backspace = unbind, Esc = cancel) <" : a.label + ": " + Binds.describe(a);
            addRenderableWidget(Button.builder(Component.literal(label), b -> { listening = a; prevDown.clear(); rebuild(); })
                    .bounds(x, y + i * 22, w, 20).build());
        }
        int by = y + ROWS * 22 + 4;
        addRenderableWidget(Button.builder(Component.literal("Geyser gestures: " + (Binds.gestures ? "ON" : "OFF")),
                b -> { Binds.gestures = !Binds.gestures; Binds.save(); rebuild(); }).bounds(x, by, w / 2 - 2, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset all"),
                b -> { Binds.resetAll(); Binds.save(); rebuild(); }).bounds(x + w / 2 + 2, by, w / 2 - 2, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x, by + 24, w, 20).build());
    }

    private void rebuild() { clearWidgets(); init(); }

    private void finish() { listening = null; prevDown.clear(); Binds.save(); rebuild(); }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int max = Math.max(0, Act.values().length - ROWS);
        int next = Math.max(0, Math.min(max, offset - (int) Math.signum(sy)));
        if (next != offset) { offset = next; rebuild(); }
        return true;
    }

    /** Key capture is done by polling so it doesn't depend on Screen key-event signatures. */
    @Override
    public void tick() {
        super.tick();
        if (listening == null) return;
        Set<Integer> now = new HashSet<>();
        for (int c = 32; c <= 348; c++) if (Keys.down(c)) now.add(c);
        if (now.contains(256)) { listening = null; prevDown.clear(); rebuild(); return; }              // Esc
        if (now.contains(259) || now.contains(261)) { Binds.set(listening, -1, false, false, false); finish(); return; } // Backspace/Delete
        for (int c : now) {
            if (!prevDown.contains(c) && !Keys.isModifier(c)) {
                Binds.set(listening, c, now.contains(340) || now.contains(344), now.contains(341) || now.contains(345), now.contains(342) || now.contains(346));
                finish();
                return;
            }
        }
        if (now.isEmpty() && !prevDown.isEmpty() && prevDown.stream().allMatch(Keys::isModifier)) { // a modifier key on its own
            Binds.set(listening, prevDown.iterator().next(), false, false, false);
            finish();
            return;
        }
        prevDown.clear(); prevDown.addAll(now);
    }

    @Override public boolean isPauseScreen() { return false; }
}
