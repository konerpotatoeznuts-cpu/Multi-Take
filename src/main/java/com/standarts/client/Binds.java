package com.standarts.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Rebindable controls with optional held modifiers (Shift/Ctrl/Alt), e.g. Shift+2.
 * Polled from raw key state, so they never fight with vanilla key mappings. Saved in config/standarts-controls.json.
 */
public final class Binds {
    public static final class B {
        public int key; public boolean shift, ctrl, alt;
        B(int k) { key = k; }
    }

    private static final Map<Act, B> MAP = new EnumMap<>(Act.class);
    private static final boolean[] prev = new boolean[Act.values().length];
    private static final boolean[] fired = new boolean[Act.values().length];
    /** Geyser/Bedrock gestures (double-Shift combos, Shift+right-click). */
    public static boolean gestures = true;

    static { resetAll(); }

    public static void resetAll() { for (Act a : Act.values()) MAP.put(a, new B(a.defaultKey)); }

    public static B get(Act a) { return MAP.get(a); }

    public static void set(Act a, int key, boolean shift, boolean ctrl, boolean alt) {
        B b = MAP.get(a); b.key = key; b.shift = shift; b.ctrl = ctrl; b.alt = alt;
    }

    private static boolean modsHeld(B b) {
        return (!b.shift || Keys.shift()) && (!b.ctrl || Keys.ctrl()) && (!b.alt || Keys.alt());
    }

    private static boolean superset(B big, B small) { // big requires everything small does, plus more
        boolean all = (big.shift || !small.shift) && (big.ctrl || !small.ctrl) && (big.alt || !small.alt);
        boolean more = (big.shift && !small.shift) || (big.ctrl && !small.ctrl) || (big.alt && !small.alt);
        return all && more;
    }

    /** Call once per client tick. */
    public static void poll(boolean screenOpen) {
        for (Act a : Act.values()) {
            B b = MAP.get(a);
            boolean ok = b.key >= 0 && Keys.down(b.key) && modsHeld(b);
            if (ok) { // the most specific combo on the same key wins (Shift+2 beats plain 2)
                for (Act o : Act.values()) {
                    B ob = MAP.get(o);
                    if (o != a && ob.key == b.key && superset(ob, b) && modsHeld(ob)) { ok = false; break; }
                }
            }
            fired[a.ordinal()] = !screenOpen && ok && !prev[a.ordinal()];
            prev[a.ordinal()] = ok;
        }
    }

    public static boolean fired(Act a) { return fired[a.ordinal()]; }

    /** True while the binding is held down. */
    public static boolean held(Act a) { return prev[a.ordinal()]; }

    public static String describe(Act a) {
        B b = MAP.get(a);
        if (b.key < 0) return "None";
        return (b.shift ? "Shift + " : "") + (b.ctrl ? "Ctrl + " : "") + (b.alt ? "Alt + " : "") + Keys.name(b.key);
    }

    /** Main keys of the bindings that matter right now (used to temporarily free conflicting vanilla keys). */
    public static Set<Integer> activeCodes(boolean summoned, int mode) {
        Set<Integer> out = new HashSet<>();
        for (Act a : Act.values()) {
            boolean active = switch (a) {
                case SUMMON -> true;
                case BARRAGE, NICE_GUTS, MENU -> summoned;
                case DASH, ULT -> mode != 0;
                case SKILL1, SKILL2, SKILL3, SKILL4 -> mode == 1 || mode == 2;
                case MOVE1, MOVE2, MOVE3, MOVE4 -> mode == 3;
                case ITEMS -> mode != 0;
                case COIN -> summoned;
                case CHARACTERS -> false;
                case BLOCK -> mode == 3;
            };
            int k = MAP.get(a).key;
            if (active && k > 0 && !Keys.isModifier(k)) out.add(k);
        }
        return out;
    }

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("standarts-controls.json"); }

    public static void load() {
        try {
            Path p = path();
            if (!Files.exists(p)) { save(); return; }
            JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
            if (o.has("gestures")) gestures = o.get("gestures").getAsBoolean();
            JsonObject acts = o.has("actions") ? o.getAsJsonObject("actions") : new JsonObject();
            for (Act a : Act.values()) {
                if (!acts.has(a.name())) continue;
                JsonObject j = acts.getAsJsonObject(a.name());
                B b = MAP.get(a);
                b.key = j.get("key").getAsInt();
                b.shift = j.has("shift") && j.get("shift").getAsBoolean();
                b.ctrl = j.has("ctrl") && j.get("ctrl").getAsBoolean();
                b.alt = j.has("alt") && j.get("alt").getAsBoolean();
            }
        } catch (Exception ignored) { /* keep defaults */ }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("gestures", gestures);
            JsonObject acts = new JsonObject();
            for (Act a : Act.values()) {
                B b = MAP.get(a);
                JsonObject j = new JsonObject();
                j.addProperty("key", b.key); j.addProperty("shift", b.shift);
                j.addProperty("ctrl", b.ctrl); j.addProperty("alt", b.alt);
                acts.add(a.name(), j);
            }
            o.add("actions", acts);
            Files.writeString(path(), new GsonBuilder().setPrettyPrinting().create().toJson(o));
        } catch (Exception ignored) { }
    }
}
