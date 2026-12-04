package com.standarts.modes;

import com.standarts.fx.Fx;
import com.standarts.fx.ModSounds;
import com.standarts.stand.StandManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;

/**
 * Weakness: signal dependency. Confusion (nausea/blindness), stress (low health), hunger and distractions (taking hits)
 * drain the signal; when it gets low the stand lags (inputs ignored for a moment) or corrupts (some inputs dropped).
 */
public final class Signal {
    private static final class S { float v = 100f; long lagUntil; int lastSent = -1; }
    private static final Map<UUID, S> M = new HashMap<>();

    private static S s(ServerPlayer p) { return M.computeIfAbsent(p.getUUID(), k -> new S()); }

    public static void tick(ServerPlayer p) {
        S x = s(p);
        long n = ModeManager.now(p);
        float rate = 0.35f;
        if (p.getHealth() < p.getMaxHealth() * 0.35f) rate -= 0.9f;                                   // stress
        if (p.getFoodData().getFoodLevel() <= 6) rate -= 0.5f;                                        // hunger
        if (p.hasEffect(MobEffects.NAUSEA) || p.hasEffect(MobEffects.BLINDNESS)) rate -= 0.8f;        // confusion
        x.v = Math.max(0f, Math.min(100f, x.v + rate));
        if (StandManager.get(p) != null && x.v < 35f && n >= x.lagUntil && p.getRandom().nextFloat() < 0.012f) {
            x.lagUntil = n + 30;
            lagFx(p);
        }
        if (n % 10 == 0 && (int) x.v != x.lastSent) { x.lastSent = (int) x.v; Fx.signal(p, x.lastSent); }
    }

    /** Distractions: taking damage knocks the signal down. */
    public static void hit(ServerPlayer p, float amount) {
        S x = s(p);
        x.v = Math.max(0f, x.v - 8f - amount * 1.5f);
    }

    /** True if this input is lost to lag/corruption (only while the stand is out). */
    public static boolean blocks(ServerPlayer p) {
        if (StandManager.get(p) == null) return false;
        S x = s(p);
        if (ModeManager.now(p) < x.lagUntil) return true;
        if (x.v < 20f && p.getRandom().nextFloat() < 0.3f) { lagFx(p); return true; }
        return false;
    }

    private static void lagFx(ServerPlayer p) {
        Fx.glitch((ServerLevel) p.level(), p.position().add(0, 1, 0));
        Fx.play((ServerLevel) p.level(), p.position(), ModSounds.HIT_CONFIRM, 0.8f, 0.5f);
        p.sendOverlayMessage(Component.literal("\u00a7cLAG! signal lost"));
    }
}
