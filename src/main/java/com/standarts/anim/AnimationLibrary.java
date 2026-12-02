package com.standarts.anim;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.*;

/**
 * Placeholder animation system. Clips are JSON files in data/standarts/animations/.
 * Format: {"length":ticks,"loop":bool,"keyframes":[{"t":0,"right_arm":[x,y,z],...}]}  (degrees)
 * Bones: head, body, right_arm, left_arm, right_leg, left_leg (and "item" for item clips).
 * Replace the placeholder files with your own, or swap this class for GeckoLib/PlayerAnimator later.
 */
public final class AnimationLibrary {
    public record Frame(float t, Map<String, float[]> bones) {}

    public record Clip(float length, boolean loop, List<Frame> frames) {
        public Map<String, float[]> sample(float tick) {
            if (frames.isEmpty()) return Map.of();
            float t = loop && length > 0 ? tick % length : Math.min(tick, length);
            Frame a = frames.get(0), b = frames.get(frames.size() - 1);
            for (int i = 0; i < frames.size() - 1; i++) {
                if (t >= frames.get(i).t() && t <= frames.get(i + 1).t()) { a = frames.get(i); b = frames.get(i + 1); break; }
            }
            float span = b.t() - a.t();
            float k = span <= 0 ? 0 : Math.max(0, Math.min(1, (t - a.t()) / span));
            Map<String, float[]> out = new HashMap<>();
            for (var e : a.bones().entrySet()) {
                float[] from = e.getValue(), to = b.bones().getOrDefault(e.getKey(), from);
                out.put(e.getKey(), new float[]{from[0] + (to[0] - from[0]) * k, from[1] + (to[1] - from[1]) * k, from[2] + (to[2] - from[2]) * k});
            }
            return out;
        }
    }

    private static final Map<String, Clip> CACHE = new HashMap<>();

    public static Clip get(String name) {
        Clip c = CACHE.get(name);
        if (c == null) { c = load(name); CACHE.put(name, c); }
        return c;
    }

    private static Clip load(String name) {
        try (InputStream in = AnimationLibrary.class.getResourceAsStream("/data/standarts/animations/" + name + ".json")) {
            if (in == null) return new Clip(0, false, List.of());
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
            List<Frame> frames = new ArrayList<>();
            for (JsonElement fe : o.getAsJsonArray("keyframes")) {
                JsonObject f = fe.getAsJsonObject();
                Map<String, float[]> bones = new HashMap<>();
                for (var e : f.entrySet()) {
                    if (e.getKey().equals("t")) continue;
                    var arr = e.getValue().getAsJsonArray();
                    bones.put(e.getKey(), new float[]{arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat()});
                }
                frames.add(new Frame(f.get("t").getAsFloat(), bones));
            }
            return new Clip(o.get("length").getAsFloat(), o.has("loop") && o.get("loop").getAsBoolean(), frames);
        } catch (Exception ex) {
            return new Clip(0, false, List.of());
        }
    }
}
