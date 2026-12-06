package com.standarts.modes;

import com.standarts.fx.Fx;
import com.standarts.fx.ModSounds;
import com.standarts.net.ActionPayload;
import com.standarts.stand.StandEntity;
import com.standarts.stand.StandManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side logic for the "copy a video game" ability. Original re-creations of each game's moves and feel
 * (not ports of any game's code or assets). Tuning constants are at the top of each section.
 *
 *  - SONIC:   Sonic Generations (modern Sonic): boost, homing attack, stomp, slide, quick step.
 *  - MARIO:   Super Mario 64: triple jump, long jump, backflip, wall kick, ground pound, dive, punch/kick, slide kick, caps.
 *  - SAITAMA: The Strongest Battlegrounds "The Strongest Hero": M1 combo, dash, Normal Punch, Consecutive Punches, Shove, Uppercut.
 */
public final class ModeManager {
    // ---- Saitama (The Strongest Hero) base moves: damage = fraction of target's max health, cooldown in ticks ----
    static final int NP_CD = 400, CP_CD = 300, SHOVE_CD = 200, UPPER_CD = 400;
    static final float NP_DMG = 0.31f, NP_SHOCK = 0.105f, CP_DMG = 0.145f, SHOVE_DMG = 0.069f, SHOVE_WALL = 0.129f, UPPER_DMG = 0.15f;
    // ---- Mario caps ----
    static final int CAP_TICKS = 400, CAP_CD = 800;

    private static final class PS {
        GameMode mode = GameMode.NONE;
        int combo; long lastHit;
        int groundChain; long lastLand = -99;
        boolean pounding; int poundWait;
        int spin; Vec3 spinDir = Vec3.ZERO; float spinSpeed = 1f;
        UUID homing; int homingT;
        boolean boosting; float gauge = 100f;
        int dive; long wingUntil;
        long counterUntil; int barrage; boolean awakened; int ult, lastSentUlt;
        long fireUntil; boolean oneUp; // Game Items
        int rings; long iframesUntil; Vec3 boostDir = Vec3.ZERO; int lsd; Vec3 lsdDir = Vec3.ZERO; // Sonic
        int wedges = 8; long lastHurt; // Mario power meter
        long m1Ready, blockStart, noBlockUntil, critUntil, flashUntil, wallUntil; boolean blocking, flash, inBlock; UUID wallTarget; Vec3 barrageDir = Vec3.ZERO; // Saitama
    }

    private static final Map<UUID, PS> STATE = new HashMap<>();
    private static final Map<String, Long> CD = new HashMap<>();

    private static PS st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), k -> new PS()); }
    public static GameMode mode(ServerPlayer p) { return st(p).mode; }
    public static boolean awakened(ServerPlayer p) { return st(p).awakened; }
    public static int ult(ServerPlayer p) { return st(p).ult; }
    public static void clear(ServerPlayer p) { endWing(p, st(p)); STATE.remove(p.getUUID()); }
    public static long now(ServerPlayer p) { return ((ServerLevel) p.level()).getServer().getTickCount(); }

    public static boolean cd(ServerPlayer p, String k, int ticks) {
        String key = p.getUUID() + k; long n = now(p); Long u = CD.get(key);
        if (u != null && n < u) return false;
        CD.put(key, n + ticks);
        int slot = switch (k) { case "np" -> 0; case "cp" -> 1; case "shove" -> 2; case "upper" -> 3; case "dashfb" -> 4; case "dashside" -> 5; default -> -1; };
        if (slot >= 0) Fx.cooldown(p, slot, ticks); // HUD shows the cooldown
        return true;
    }

    // ---------- helpers ----------
    public static LivingEntity frontTarget(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        boolean autoAim = mode(p) == GameMode.SAITAMA;
        LivingEntity best = null; double bd = 1e9;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
                x -> x != p && x.isAlive() && !(x instanceof StandEntity))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d > range || d < 1e-3) continue;
            if (!autoAim && to.normalize().dot(look) < 0.5) continue;
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    public static void hurt(ServerPlayer p, LivingEntity t, float dmg) {
        if (p.level() instanceof ServerLevel sl) t.hurtServer(sl, sl.damageSources().playerAttack(p), dmg);
        PS s = STATE.get(p.getUUID()); // dealing damage fills the Saitama ultimate bar / gives Sonic rings
        Fx.play((ServerLevel) p.level(), p.position(), ModSounds.HIT_CONFIRM, 0.3f, 1f);
        if (s != null && s.mode == GameMode.SONIC) {
            s.rings = Math.min(999, s.rings + 1); s.gauge = Math.min(100f, s.gauge + 8f);
            Fx.play((ServerLevel) p.level(), p.position(), ModSounds.SONIC_RING, 0.5f, 1f + Math.min(0.6f, s.rings * 0.02f));
        }
        if (s != null && s.mode == GameMode.SAITAMA && !s.awakened && t.getMaxHealth() > 0)
            s.ult = Math.min(100, s.ult + Math.round(Math.min(dmg, t.getMaxHealth()) / t.getMaxHealth() * 50f));
    }

    private static void pct(ServerPlayer p, LivingEntity t, float fraction) { hurt(p, t, t.getMaxHealth() * fraction); }

    public static void push(Entity e, Vec3 v) { e.setDeltaMovement(v); e.hurtMarked = true; }

    private static Vec3 flatLook(ServerPlayer p) {
        Vec3 l = p.getLookAngle();
        return new Vec3(l.x, 0, l.z).normalize();
    }

    private static Vec3 aim(ServerPlayer p, LivingEntity t) {
        Vec3 d = t.position().subtract(p.position());
        Vec3 f = new Vec3(d.x, 0, d.z);
        return f.lengthSqr() < 1e-6 ? flatLook(p) : f.normalize();
    }

    /** arg 0 = no input (use camera forward); otherwise arg-1-180 is the movement yaw in degrees. */
    private static Vec3 dashDir(ServerPlayer p, int arg) {
        int v = arg % 1000;
        if (v <= 0) return flatLook(p);
        double yaw = Math.toRadians(v - 1 - 180);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    private static boolean hitsWall(ServerLevel sl, LivingEntity t, Vec3 dir) {
        Vec3 from = t.position().add(0, 1, 0), to = from.add(dir.scale(2.2));
        return sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t)).getType() != HitResult.Type.MISS;
    }

    private static java.util.List<LivingEntity> near(ServerPlayer p, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                x -> x != p && x.isAlive() && !(x instanceof StandEntity));
    }

    private static void endWing(ServerPlayer p, PS s) {
        if (s.wingUntil != 0 && !p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false; p.getAbilities().flying = false; p.onUpdateAbilities();
        }
        s.wingUntil = 0;
    }

    public static void select(ServerPlayer p, int idx) {
        GameMode[] v = GameMode.values();
        if (idx < 0 || idx >= v.length) return;
        PS s = st(p); endWing(p, s); clearItems(p);
        s.mode = v[idx]; s.combo = 0; s.spin = 0; s.homing = null; s.barrage = 0; s.pounding = false;
        s.boosting = false; s.gauge = 100f; s.dive = 0; s.awakened = false; s.ult = 0; s.counterUntil = 0;
        s.rings = 0; s.boostDir = Vec3.ZERO; s.lsd = 0; s.wedges = 8; s.iframesUntil = 0;
        s.blocking = false; s.m1Ready = 0; s.flash = false; s.wallUntil = 0;
        p.sendSystemMessage(Component.literal("Game mode: " + s.mode.display));
        StandManager.sync(p);
    }

    // ---------- input actions ----------
    public static void onAction(ServerPlayer p, int action, int arg) {
        PS s = st(p);
        if (isStunned(p) && action != ActionPayload.DASH && action != ActionPayload.BLOCK_OFF) return; // ragdolled / stunned
        if (action == ActionPayload.ULT) { if (s.mode == GameMode.SONIC) lightSpeedDash(p, s); else awaken(p, s); return; }
        switch (s.mode) {
            case SONIC -> sonic(p, s, action, arg);
            case MARIO -> mario(p, s, action, arg);
            case SAITAMA -> saitama(p, s, action, arg);
            default -> { }
        }
    }

    // ===== SONIC (Generations, modern Sonic) =====
    private static void sonic(ServerPlayer p, PS s, int a, int arg) {
        ServerLevel sl = (ServerLevel) p.level();
        switch (a) {
            case ActionPayload.JUMP_AIR -> { // homing attack (jump again in air near an enemy)
                LivingEntity t = frontTarget(p, 14);
                if (t != null) { s.homing = t.getUUID(); s.homingT = 25; Fx.play(sl, p.position(), ModSounds.SONIC_HOMING, 1f, 1f); }
            }
            case ActionPayload.SNEAK_AIR -> {
                if (s.boosting) return; // Shift while boosting = drift
                if (!p.onGround()) { s.pounding = true; push(p, new Vec3(0, -2.2, 0)); Fx.play(sl, p.position(), ModSounds.SONIC_STOMP, 1f, 1f); }              // stomp
                else if ((arg & 4) != 0 && cd(p, "slide", 20)) { s.spin = 10; s.spinDir = flatLook(p); s.spinSpeed = 1.0f; Fx.play(sl, p.position(), ModSounds.SONIC_SLIDE, 1f, 1f); } // slide
            }
            case ActionPayload.SKILL1 -> { if (!s.boosting && s.gauge > 10) { s.boosting = true; Fx.play(sl, p.position(), ModSounds.SONIC_BOOST, 1f, 1f); } else s.boosting = false; } // boost toggle
            case ActionPayload.DASH -> { // quick step (side dodge)
                if (arg != 0 && cd(p, "qstep", 10)) {
                    float yaw = p.getYRot() * (float) (Math.PI / 180.0);
                    Vec3 left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
                    push(p, left.scale(arg == 1 ? 1.1 : -1.1).add(0, 0.05, 0)); Fx.play(sl, p.position(), ModSounds.SONIC_QUICKSTEP, 1f, 1f);
                }
            }
            default -> { } // TODO: drift, light speed dash, rings
        }
    }

    // ===== MARIO (Super Mario 64) =====
    private static void mario(ServerPlayer p, PS s, int a, int arg) {
        ServerLevel sl = (ServerLevel) p.level();
        long n = now(p);
        switch (a) {
            case ActionPayload.JUMP_GROUND -> { // arg bit1 = moving, bit2 = crouching
                boolean moving = (arg & 4) != 0, crouch = (arg & 2) != 0;
                Vec3 f = flatLook(p);
                if (crouch && moving) { push(p, f.scale(1.15).add(0, 0.38, 0)); s.groundChain = 0; Fx.play(sl, p.position(), ModSounds.MARIO_LONGJUMP, 1f, 1f); }        // long jump
                else if (crouch) { push(p, f.scale(-0.25).add(0, 0.78, 0)); s.groundChain = 0; Fx.play(sl, p.position(), ModSounds.MARIO_JUMP, 1f, 0.8f); }            // backflip
                else {
                    s.groundChain = (moving && n - s.lastLand <= 12) ? Math.min(s.groundChain + 1, 2) : 0;
                    if (s.groundChain == 1) { push(p, f.scale(0.22).add(0, 0.52, 0)); Fx.play(sl, p.position(), ModSounds.MARIO_JUMP, 1f, 1.15f); }                           // double jump
                    else if (s.groundChain == 2) { push(p, f.scale(0.25).add(0, 0.78, 0)); Fx.play(sl, p.position(), ModSounds.MARIO_JUMP, 1f, 1.35f); }                       // triple jump
                }
            }
            case ActionPayload.JUMP_AIR -> { // wall kick (arg 1 = touching a wall)
                if ((arg & 8) != 0 && cd(p, "wallkick", 6)) { push(p, flatLook(p).scale(-0.5).add(0, 0.65, 0)); p.resetFallDistance(); Fx.play(sl, p.position(), ModSounds.MARIO_WALLKICK, 1f, 1f); }
            }
            case ActionPayload.SNEAK_AIR -> { // ground pound: spin-hover, then plunge
                if (!p.onGround() && !s.pounding) { s.pounding = true; s.poundWait = 8; Fx.play(sl, p.position(), ModSounds.MARIO_POUND_SPIN, 1f, 1f); }
            }
            case ActionPayload.ATTACK -> {
                if (s.fireUntil > n && cd(p, "fireball", 8)) fireShot(p);
                if (!p.onGround()) { // dive
                    if (cd(p, "dive", 15)) { push(p, flatLook(p).scale(1.1).add(0, -0.2, 0)); s.dive = 15; Fx.play(sl, p.position(), ModSounds.MARIO_DIVE, 1f, 1f); }
                } else if (p.isSprinting()) { // slide kick
                    if (cd(p, "slidekick", 25)) { s.spin = 8; s.spinDir = flatLook(p); s.spinSpeed = 0.9f; Fx.play(sl, p.position(), ModSounds.MARIO_KICK, 1f, 1f); }
                } else if (cd(p, "punch", 5)) { // punch, punch, kick
                    if (n - s.lastHit > 20) s.combo = 0;
                    s.combo++; s.lastHit = n;
                    LivingEntity t = frontTarget(p, 2.8);
                    Fx.play(sl, p.position(), s.combo >= 3 ? ModSounds.MARIO_KICK : ModSounds.MARIO_PUNCH, 1f, 1f);
                    boolean kick = s.combo >= 3;
                    if (t != null) {
                        t.invulnerableTime = 0; hurt(p, t, kick ? 4f : 2f);
                        if (kick) push(t, aim(p, t).scale(1.0).add(0, 0.4, 0));
                        Fx.burst(sl, t.getBoundingBox().getCenter(), 6, 0.3);
                    }
                    if (kick) s.combo = 0;
                }
            }
            case ActionPayload.SKILL1 -> { // Wing Cap: flight
                if (cd(p, "wing", CAP_CD)) {
                    s.wingUntil = n + CAP_TICKS;
                    p.getAbilities().mayfly = true; p.onUpdateAbilities();
                    p.sendSystemMessage(Component.literal("Wing Cap!")); Fx.play(sl, p.position(), ModSounds.MARIO_CAP, 1f, 1f);
                }
            }
            case ActionPayload.SKILL2 -> { // Metal Cap: invulnerable, breathes underwater
                if (cd(p, "metal", CAP_CD)) {
                    p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, CAP_TICKS, 4));
                    p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, CAP_TICKS, 0));
                    p.sendSystemMessage(Component.literal("Metal Cap!")); Fx.play(sl, p.position(), ModSounds.MARIO_CAP, 1f, 0.8f);
                }
            }
            case ActionPayload.SKILL3 -> { // Vanish Cap: invisible
                if (cd(p, "vanish", CAP_CD)) {
                    p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, CAP_TICKS, 0));
                    p.sendSystemMessage(Component.literal("Vanish Cap!")); Fx.play(sl, p.position(), ModSounds.MARIO_CAP, 1f, 1.25f);
                }
            }
            default -> { }
        }
    }

    // ===== SAITAMA (The Strongest Battlegrounds - The Strongest Hero) =====
    // Numbers from the game's wiki: M1 3/3/4/4% (14%), 4th hit ragdolls (2s), forward/back dash 5s, side dash 2s,
    // perfect block window ~0.2s, no blocking for ~0.2s after an M1, wall combo +12% (5s). Hitboxes hit EVERYONE in front.

    private static final Map<UUID, Long> STUN = new HashMap<>(), IMMUNE = new HashMap<>();

    private static long nowOf(Entity e) { return ((ServerLevel) e.level()).getServer().getTickCount(); }

    public static boolean isStunned(Entity e) { return STUN.getOrDefault(e.getUUID(), 0L) > nowOf(e); }

    /** Short hit-stun (no actions); stacks with combos. */
    private static void hitstun(LivingEntity e, int ticks) { STUN.merge(e.getUUID(), nowOf(e) + ticks, Math::max); }

    /** Ragdoll: knocked flying, can't act for 2s, then 0.5s stun immunity. */
    private static void ragdoll(LivingEntity t, Vec3 dir, double power) {
        long n = nowOf(t);
        if (n < IMMUNE.getOrDefault(t.getUUID(), 0L)) { push(t, dir.scale(power * 0.4).add(0, 0.2, 0)); return; }
        push(t, dir.scale(power).add(0, 0.45, 0));
        STUN.put(t.getUUID(), n + 40);
        IMMUNE.put(t.getUUID(), n + 50);
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 6, false, false, false));
    }

    /** A side or back dash while grounded and ragdolled gets you up early. */
    private static void ragdollCancel(ServerPlayer p, long n) {
        STUN.remove(p.getUUID());
        IMMUNE.put(p.getUUID(), n + 10);
        p.removeEffect(MobEffects.SLOWNESS);
    }

    private static void breakGuard(LivingEntity t) {
        if (!(t instanceof ServerPlayer tp)) return;
        PS ts = STATE.get(tp.getUUID());
        if (ts != null && ts.blocking) {
            ts.blocking = false;
            hitstun(tp, 30);
            Fx.shockwave((ServerLevel) tp.level(), tp.position().add(0, 1, 0));
            tp.sendOverlayMessage(Component.literal("\u00a7cGuard broken!"));
        }
    }

    /** Everyone within range in front of the player (wide arc; targets very close always count). */
    private static List<LivingEntity> arc(ServerPlayer p, Vec3 dir, double range, double halfAngleDeg) {
        Vec3 origin = p.position();
        double cosMin = Math.cos(Math.toRadians(halfAngleDeg));
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : near(p, range + 1.5)) {
            Vec3 to = e.position().subtract(origin);
            Vec3 flat = new Vec3(to.x, 0, to.z);
            double d = flat.length();
            if (d > range + e.getBbWidth() / 2 + 0.3) continue;
            if (Math.abs(to.y) > 2.5) continue;
            if (d > 0.9 && flat.normalize().dot(dir) < cosMin) continue;
            out.add(e);
        }
        return out;
    }

    /** For the stand's attacks: everyone in front of the owner. */
    public static List<LivingEntity> targetsAhead(ServerPlayer p, double range, double halfAngleDeg) {
        return arc(p, flatLook(p), range, halfAngleDeg);
    }

    /** Direction the character faces: client sends its facing yaw as (yaw + 180 + 1) in the low 3 digits of arg; 0 = camera. */
    private static Vec3 faceDir(ServerPlayer p, int arg) {
        int v = arg % 1000;
        if (v <= 0) return flatLook(p);
        double yaw = Math.toRadians(v - 1 - 180);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    private static void saitama(ServerPlayer p, PS s, int a, int arg) {
        long n = now(p);
        if (s.awakened && a >= ActionPayload.SKILL1 && a <= ActionPayload.SKILL4) { ultimate(p, s, a - ActionPayload.SKILL1); return; }
        switch (a) {
            case ActionPayload.BLOCK_ON -> { if (n >= s.noBlockUntil && !isStunned(p)) { s.blocking = true; s.blockStart = n; } }
            case ActionPayload.BLOCK_OFF -> s.blocking = false;
            case ActionPayload.ATTACK -> m1(p, s, n, arg);
            case ActionPayload.DASH -> saiDash(p, s, n, arg);
            case ActionPayload.SKILL1 -> normalPunch(p, s, n, arg);
            case ActionPayload.SKILL2 -> {
                if (s.blocking || !cd(p, "cp", CP_CD)) return;
                s.barrage = 40; s.barrageDir = faceDir(p, arg);
                Fx.play((ServerLevel) p.level(), p.position(), ModSounds.SAI_CP, 1f, 1f);
            }
            case ActionPayload.SKILL3 -> shove(p, s, n, arg);
            case ActionPayload.SKILL4 -> uppercut(p, s, n, arg);
            default -> { }
        }
    }

    private static void m1(ServerPlayer p, PS s, long n, int arg) {
        if (s.blocking || n < s.m1Ready) return;
        ServerLevel sl = (ServerLevel) p.level();
        if (n - s.lastHit > 24) s.combo = 0;
        s.combo++; s.lastHit = n; s.noBlockUntil = n + 4;
        boolean last = s.combo >= 4;
        s.m1Ready = n + (last ? 14 : 7);
        Vec3 dir = faceDir(p, arg);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        float f = s.combo >= 3 ? 0.04f : 0.03f;
        boolean flash = s.flash && n < s.flashUntil; // Black Flash: 6x
        if (flash) { f *= 6f; s.flash = false; }
        for (LivingEntity t : arc(p, dir, 3.4, 75)) {
            Vec3 c = t.getBoundingBox().getCenter();
            t.invulnerableTime = 0;
            pct(p, t, f);
            hitstun(t, 8);
            Fx.burst(sl, c, last ? 20 : 6, 0.3);
            if (flash) Fx.blackFlash(sl, c);
            if (last) {
                ragdoll(t, dir, 1.6);
                Fx.debris(sl, t.position(), 14, 0.7, 0.4);
                if (hitsWall(sl, t, dir)) { s.wallTarget = t.getUUID(); s.wallUntil = n + 8; } // forward dash now = wall combo
            } else push(t, dir.scale(0.12).add(0, 0.02, 0));
            if (t.isDeadOrDying()) finisher(p, t, 0);
        }
        Fx.play(sl, p.position(), ModSounds.SAI_M1, 1f, last ? 0.75f : 1.1f);
        if (last) s.combo = 0;
    }

    /** Dash: client moves you instantly; the server handles cooldowns, i-frames, dash hit and wall combo. arg = type*1000 + yaw. */
    private static void saiDash(ServerPlayer p, PS s, long n, int arg) {
        int type = arg / 1000; // 0 forward, 1 side, 2 back
        boolean side = type == 1;
        if (isStunned(p)) { if (type == 0 || !p.onGround()) return; ragdollCancel(p, n); }
        if (!cd(p, side ? "dashside" : "dashfb", side ? 40 : 100)) return;
        ServerLevel sl = (ServerLevel) p.level();
        s.noBlockUntil = n + 4; s.blocking = false;
        Vec3 dir = dashDir(p, arg);
        if (type != 0) p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6, 4, false, false, false)); // evasive i-frames
        Fx.burst(sl, p.position().add(0, 0.5, 0), 15, 0.4);
        Fx.play(sl, p.position(), ModSounds.SAI_DASH, 1f, 1f);
        if (type != 0) return;
        for (LivingEntity t : arc(p, dir, 3.5, 50)) { // forward dash hits for 4%
            t.invulnerableTime = 0; pct(p, t, 0.04f); hitstun(t, 6);
            push(t, dir.scale(0.3).add(0, 0.1, 0));
            Fx.burst(sl, t.getBoundingBox().getCenter(), 8, 0.3);
        }
        if (n < s.wallUntil && s.wallTarget != null && cd(p, "wallcombo", 100)) { // wall combo: +12%
            Entity w = sl.getEntity(s.wallTarget);
            if (w instanceof LivingEntity wt && wt.isAlive()) {
                wt.invulnerableTime = 0; pct(p, wt, 0.12f); hitstun(wt, 20);
                Fx.debris(sl, wt.position(), 30, 1.0, 0.6); Fx.shockwave(sl, wt.getBoundingBox().getCenter()); Fx.shake(p, 6);
                Fx.play(sl, wt.position(), ModSounds.BIG_IMPACT, 0.9f, 1.1f);
                if (wt.isDeadOrDying()) finisher(p, wt, 0);
            }
            s.wallUntil = 0;
        }
    }

    private static void normalPunch(ServerPlayer p, PS s, long n, int arg) { // 31% up close (block break), shock wave 10.5% far
        if (s.blocking || !cd(p, "np", NP_CD)) return;
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 dir = faceDir(p, arg);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        s.noBlockUntil = n + 6;
        Fx.play(sl, p.position(), ModSounds.SAI_NP, 1f, 1f);
        for (LivingEntity t : arc(p, dir, 6.5, 40)) {
            Vec3 c = t.getBoundingBox().getCenter();
            t.invulnerableTime = 0;
            if (p.distanceTo(t) <= 4.5) {
                breakGuard(t);
                pct(p, t, NP_DMG); ragdoll(t, dir, 2.6);
                Fx.burst(sl, c, 50, 0.6); Fx.shockwave(sl, c); Fx.debris(sl, t.position(), 30, 1.2, 0.5); Fx.smoke(sl, c, 12);
                TRAILS.put(t.getUUID(), 25); Fx.shake(p, 4); Fx.play(sl, t.position(), ModSounds.BIG_IMPACT, 0.9f, 1f);
                if (t.isDeadOrDying()) finisher(p, t, 0);
            } else {
                pct(p, t, NP_SHOCK); hitstun(t, 10); push(t, dir.scale(1.2).add(0, 0.4, 0));
                Fx.burst(sl, c, 20, 0.5);
            }
        }
    }

    private static void shove(ServerPlayer p, PS s, long n, int arg) { // 6.9% (12.9% into a wall), block break
        if (s.blocking || !cd(p, "shove", SHOVE_CD)) return;
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 dir = faceDir(p, arg);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        s.noBlockUntil = n + 6;
        for (LivingEntity t : arc(p, dir, 3.4, 60)) {
            Vec3 c = t.getBoundingBox().getCenter();
            breakGuard(t);
            t.invulnerableTime = 0;
            boolean wall = hitsWall(sl, t, dir);
            pct(p, t, wall ? SHOVE_WALL : SHOVE_DMG);
            hitstun(t, 14); push(t, dir.scale(1.8).add(0, 0.2, 0));
            Fx.play(sl, t.position(), ModSounds.SAI_SHOVE, 1f, 1f);
            Fx.burst(sl, c, 15, 0.4); Fx.shockwave(sl, c); Fx.smoke(sl, c, 8); TRAILS.put(t.getUUID(), 15);
            if (wall) Fx.debris(sl, t.position().add(dir.scale(1.5)), 20, 0.8, 0.4);
            if (t.isDeadOrDying()) finisher(p, t, 2);
        }
    }

    private static void uppercut(ServerPlayer p, PS s, long n, int arg) { // 15%, launches, block break
        if (s.blocking || !cd(p, "upper", UPPER_CD)) return;
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 dir = faceDir(p, arg);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        s.noBlockUntil = n + 6;
        boolean hit = false;
        for (LivingEntity t : arc(p, dir, 3.8, 45)) {
            hit = true;
            breakGuard(t);
            t.invulnerableTime = 0;
            pct(p, t, UPPER_DMG); hitstun(t, 20);
            push(t, dir.scale(0.2).add(0, 1.3, 0));
            Fx.play(sl, t.position(), ModSounds.SAI_UPPER, 1f, 1f);
            Fx.burst(sl, t.getBoundingBox().getCenter(), 25, 0.5);
            Fx.debris(sl, t.position(), 24, 0.7, 0.8); Fx.trail(sl, t.position().add(0, 1, 0)); TRAILS.put(t.getUUID(), 20);
            if (hitsWall(sl, t, dir)) { s.wallTarget = t.getUUID(); s.wallUntil = n + 8; }
            if (t.isDeadOrDying()) finisher(p, t, 3);
        }
        if (hit) push(p, new Vec3(0, 0.6, 0));
    }

    private static void barrageTick(ServerPlayer p, PS s, ServerLevel sl) { // Consecutive Punches: 20 hits adding up to 14.5%, last hit ragdolls
        if (s.barrage <= 0) return;
        if (isStunned(p)) { s.barrage = 0; return; }
        if (s.barrage % 2 == 0) {
            p.swing(s.barrage % 4 == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
            for (LivingEntity t : arc(p, s.barrageDir, 4.0, 50)) {
                Vec3 c = t.getBoundingBox().getCenter();
                t.invulnerableTime = 0; hurt(p, t, t.getMaxHealth() * CP_DMG / 20f); push(t, Vec3.ZERO); hitstun(t, 6);
                Fx.burst(sl, c, 4, 0.3); Fx.fists(sl, c, 3);
                if (s.barrage % 8 == 0) Fx.shockwave(sl, c);
                if (s.barrage == 2) ragdoll(t, s.barrageDir, 1.8);
                if (t.isDeadOrDying()) finisher(p, t, 1);
            }
        }
        s.barrage--;
    }

    private static void blockTick(ServerPlayer p, PS s, ServerLevel sl, long n) {
        if (!s.blocking) return;
        if (isStunned(p)) { s.blocking = false; return; }
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 6, 1, false, false, false)); // blocking slows you
        if (n % 3 == 0) {
            Vec3 f = flatLook(p);
            Fx.pixels(sl, p.position().add(f.scale(0.9)).add(0, 1.1, 0), 0x4AA3FF, 3, 0.45);
        }
    }

    /** Hold F: 180-degree front guard. Perfect block (~0.2s window) negates the hit and staggers the attacker;
     *  two in a row set up a Black Flash (6x M1). A normal block takes 10%. Returns true if the vanilla hit is cancelled. */
    public static boolean tryBlock(ServerPlayer p, DamageSource src, float amount) {
        PS s = st(p);
        if (s.mode != GameMode.SAITAMA || !s.blocking || s.inBlock) return false;
        Entity att = src.getEntity();
        if (att != null) {
            Vec3 to = att.position().subtract(p.position());
            if ((to.x * to.x + to.z * to.z) > 1e-4 && new Vec3(to.x, 0, to.z).normalize().dot(flatLook(p)) < 0) return false; // from behind
        }
        ServerLevel sl = (ServerLevel) p.level();
        long n = now(p);
        if (n - s.blockStart <= 4) { // perfect block
            if (att instanceof LivingEntity le) hitstun(le, 20);
            Fx.shockwave(sl, p.position().add(0, 1, 0)); Fx.glitch(sl, p.position().add(0, 1, 0));
            Fx.play(sl, p.position(), ModSounds.HIT_CONFIRM, 1f, 1.6f);
            if (n < s.critUntil) { s.flash = true; s.flashUntil = n + 80; s.critUntil = 0; p.sendOverlayMessage(Component.literal("\u00a7cBLACK FLASH ready")); }
            else { s.critUntil = n + 80; p.sendOverlayMessage(Component.literal("\u00a7bCritical Hit ready")); }
            return true;
        }
        s.inBlock = true;
        try { p.hurtServer(sl, src, amount * 0.1f); } finally { s.inBlock = false; }
        Fx.pixels(sl, p.position().add(0, 1.1, 0), 0x4AA3FF, 8, 0.5);
        return true;
    }

    // ---------- Game Items support ----------
    public static void addRings(ServerPlayer p, int n) { PS s = st(p); s.rings = Math.min(999, s.rings + n); }
    public static void fillBoost(ServerPlayer p) { st(p).gauge = 100f; }
    public static void addWedges(ServerPlayer p, int n) { PS s = st(p); s.wedges = Math.min(8, s.wedges + n); }
    public static void fireFlower(ServerPlayer p, int ticks) { st(p).fireUntil = now(p) + ticks; }
    public static void oneUp(ServerPlayer p) { st(p).oneUp = true; }
    public static void addUlt(ServerPlayer p, int n) {
        PS s = st(p);
        if (s.mode == GameMode.SAITAMA && !s.awakened) { s.ult = Math.min(100, s.ult + n); StandManager.sync(p); }
    }

    /** Items vanish when the game is switched. */
    private static void clearItems(ServerPlayer p) {
        PS s = st(p);
        s.fireUntil = 0; s.oneUp = false;
        p.removeEffect(MobEffects.SPEED); p.removeEffect(MobEffects.RESISTANCE); p.removeEffect(MobEffects.GLOWING);
        p.removeEffect(MobEffects.REGENERATION); p.removeEffect(MobEffects.ABSORPTION);
    }

    /** Fire Flower: a ranged fire shot on every attack while it lasts. */
    private static void fireShot(ServerPlayer p) {
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (int i = 1; i < 14; i++) { Vec3 q = eye.add(look.scale(i)); sl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0.01); }
        LivingEntity t = frontTarget(p, 14);
        if (t != null) { hurt(p, t, 4f); t.igniteForSeconds(3); Fx.burst(sl, t.getBoundingBox().getCenter(), 10, 0.3); }
        Fx.play(sl, p.position(), ModSounds.SONIC_HOMING, 0.8f, 1.5f);
    }

    private static final Map<UUID, Integer> TRAILS = new HashMap<>();

    /** Smoke trail behind launched targets; called once per server tick. */
    public static void tickGlobal(net.minecraft.server.MinecraftServer server) {
        if (TRAILS.isEmpty()) return;
        var it = TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Entity ent = null; ServerLevel where = null;
            for (ServerLevel lv : server.getAllLevels()) { ent = lv.getEntity(e.getKey()); if (ent != null) { where = lv; break; } }
            if (ent == null || e.getValue() <= 0) { it.remove(); continue; }
            Fx.smoke(where, ent.position().add(0, 1, 0), 3);
            e.setValue(e.getValue() - 1);
        }
    }

    /** Finisher: a bigger flourish when one of your moves kills the target (0 Normal Punch / M1, 1 Consecutive, 2 Shove, 3 Uppercut). */
    private static void finisher(ServerPlayer p, LivingEntity t, int kind) {
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 c = t.getBoundingBox().getCenter();
        switch (kind) {
            case 0 -> { Fx.shockwave(sl, c); Fx.shockwave(sl, c.add(0, 0.5, 0)); Fx.debrisRing(sl, t.position(), 28, 0.7); Fx.shake(p, 8); }
            case 1 -> { Fx.fists(sl, c, 28); Fx.rays(sl, c, 20); Fx.flash(p); Fx.shake(p, 5); }
            case 2 -> { Fx.shockwave(sl, c); Fx.smoke(sl, c, 24); Fx.debris(sl, t.position(), 24, 1.0, 0.4); Fx.shake(p, 5); }
            default -> { Fx.debris(sl, t.position(), 60, 0.8, 0.9); Fx.rays(sl, c, 14); Fx.shockwave(sl, c.add(0, 1, 0)); Fx.shake(p, 6); }
        }
        Fx.play(sl, c, ModSounds.FINISHER, 1f, 1f);
    }

    /** Sonic Light Speed Dash (G): costs 10 rings, dashes in the direction you look. */
    private static void lightSpeedDash(ServerPlayer p, PS s) {
        if (s.rings < 10) { p.sendOverlayMessage(Component.literal("Need 10 rings")); return; }
        if (!cd(p, "lsd", 40)) return;
        s.rings -= 10; s.lsd = 8; s.lsdDir = p.getLookAngle();
        Fx.play((ServerLevel) p.level(), p.position(), ModSounds.SONIC_LSD, 1f, 1f);
    }

    /**
     * Sonic: rings absorb a hit (scatter, brief invulnerability). Mario: power meter loses wedges.
     * Returns true if the vanilla damage should be cancelled.
     */
    public static boolean absorbs(ServerPlayer p, DamageSource src, float amount) {
        PS s = st(p);
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false; // /kill, void
        long n = now(p);
        if (s.mode == GameMode.SONIC) {
            if (n < s.iframesUntil) return true;
            if (s.rings > 0) {
                Fx.burst((ServerLevel) p.level(), p.position().add(0, 1, 0), 60, 1.2);
                s.rings = 0; s.iframesUntil = n + 60; Fx.play((ServerLevel) p.level(), p.position(), ModSounds.SONIC_RING_LOSS, 1f, 1f);
                return true;
            }
        } else if (s.mode == GameMode.MARIO) {
            if (n < s.iframesUntil || p.hasEffect(MobEffects.RESISTANCE)) return true; // Metal Cap = invulnerable
            s.wedges -= amount >= 8 ? 3 : (amount >= 4 ? 2 : 1);
            s.iframesUntil = n + 30; s.lastHurt = n;
            if (s.wedges <= 0 && s.oneUp) {
                s.oneUp = false; s.wedges = 8;
                p.sendOverlayMessage(Component.literal("1-UP!"));
            } else if (s.wedges <= 0) {
                s.wedges = 8;
                ServerLevel sl = (ServerLevel) p.level();
                p.hurtServer(sl, sl.damageSources().genericKill(), 10000f);
            }
            return true;
        }
        return false;
    }

    /** Taking damage also fills the Saitama ultimate bar. */
    public static void onDamaged(ServerPlayer p, float amount) { /* ult bar now fills from onTaken (damage actually taken) */ }

    /** Damage actually taken (after armor/absorption) also fills the Saitama ultimate bar. */
    public static void onTaken(ServerPlayer p, float taken) {
        PS s = st(p);
        if (s.mode == GameMode.SAITAMA && !s.awakened && taken > 0)
            s.ult = Math.min(100, s.ult + Math.round(taken / p.getMaxHealth() * 75f));
    }

    /** G with a full bar: awaken. Keys 1-4 then become the four ultimates; using one ends the awakening. */
    private static void awaken(ServerPlayer p, PS s) {
        if (s.mode != GameMode.SAITAMA || s.awakened || s.ult < 100) return;
        s.awakened = true; s.ult = 0;
        Fx.burst((ServerLevel) p.level(), p.position().add(0, 1, 0), 60, 1.0);
        p.sendSystemMessage(Component.literal("Awakened!")); Fx.play((ServerLevel) p.level(), p.position(), ModSounds.AWAKEN, 1f, 1f);
        StandManager.sync(p);
    }

    /** Awakening moves (single use): 0 Death Counter, 1 Table Flip, 2 Serious Punch, 3 Omni-Directional Punch. */
    private static void ultimate(ServerPlayer p, PS s, int slot) {
        ServerLevel sl = (ServerLevel) p.level();
        s.awakened = false;
        Vec3 pc = p.position();
        switch (slot) {
            case 0 -> { // Death Counter: purple-flame stance, reacts to the next hit within 10s
                s.counterUntil = now(p) + 200;
                Fx.dcAura(sl, pc); Fx.shockwave(sl, pc.add(0, 0.5, 0)); Fx.shake(p, 4);
                p.sendSystemMessage(Component.literal("Death Counter!"));
            }
            case 1 -> { // Table Flip: the ground erupts around you
                for (LivingEntity e : near(p, 8)) { e.invulnerableTime = 0; hurt(p, e, e.getMaxHealth() * 10f); }
                Fx.debrisRing(sl, pc, 60, 0.9); Fx.debrisRing(sl, pc, 40, 0.5); Fx.debris(sl, pc, 80, 3.5, 0.9);
                Fx.shockwave(sl, pc.add(0, 0.5, 0)); Fx.shockwave(sl, pc.add(0, 1.2, 0)); Fx.smoke(sl, pc, 30); Fx.shake(p, 12);
            }
            case 2 -> { // Serious Punch: wide line ahead, 70% up close down to 12% at range
                Vec3 dir = flatLook(p);
                for (LivingEntity e : near(p, 16)) {
                    Vec3 rel = e.position().subtract(pc);
                    double along = rel.x * dir.x + rel.z * dir.z, side = Math.abs(rel.x * dir.z - rel.z * dir.x);
                    if (along < 0 || along > 14 || side > 2.5) continue;
                    e.invulnerableTime = 0; pct(p, e, (float) (0.70 - 0.58 * (along / 14.0)));
                    push(e, dir.scale(3.0).add(0, 0.8, 0));
                }
                for (int i = 1; i <= 14; i += 2) { Vec3 q = pc.add(dir.scale(i)); Fx.debris(sl, q, 14, 1.4, 0.8); Fx.shockwave(sl, q.add(0, 0.6, 0)); }
                Fx.smoke(sl, pc.add(dir.scale(4)), 30); Fx.shake(p, 14);
            }
            case 3 -> { // Omni-Directional Punch: every direction at once
                for (LivingEntity e : near(p, 10)) { e.invulnerableTime = 0; hurt(p, e, e.getMaxHealth() * 10f); }
                Fx.rays(sl, pc.add(0, 1, 0), 48); Fx.fists(sl, pc.add(0, 1, 0), 40);
                Fx.debrisRing(sl, pc, 64, 1.2); Fx.debris(sl, pc, 90, 4.0, 1.0);
                Fx.shockwave(sl, pc.add(0, 0.5, 0)); Fx.shockwave(sl, pc.add(0, 1.5, 0)); Fx.shockwave(sl, pc.add(0, 2.5, 0));
                Fx.cutscene(p, 2); Fx.shake(p, 16);
            }
            default -> { }
        }
        Fx.play(sl, pc, slot == 0 ? ModSounds.DC_STANCE : slot == 1 ? ModSounds.TABLE_FLIP : slot == 2 ? ModSounds.SERIOUS_PUNCH : ModSounds.OMNI, 1f, 1f);
        if (slot == 2) Fx.play(sl, pc, ModSounds.VOICE_SERIOUS, 1f, 1f);
        s.ult = 0;
        StandManager.sync(p);
    }

    /** Fall damage is ignored for Sonic and Mario. Returns true if the hit should be cancelled. */
    public static boolean cancelsFall(ServerPlayer p, DamageSource src) {
        GameMode m = mode(p);
        return (m == GameMode.SONIC || m == GameMode.MARIO) && src.is(DamageTypeTags.IS_FALL);
    }

    /** Death Counter hook (ultimate, not bound yet): returns true if the incoming hit should be cancelled. */
    public static boolean tryCounter(ServerPlayer p, DamageSource src) {
        PS s = st(p);
        if (s.mode != GameMode.SAITAMA || now(p) >= s.counterUntil) return false;
        if (src.getEntity() instanceof LivingEntity att) {
            ServerLevel sl = (ServerLevel) p.level();
            Vec3 c = att.getBoundingBox().getCenter();
            att.invulnerableTime = 0; hurt(p, att, att.getMaxHealth() * 10f);
            Fx.cutscene(p, 1); if (att instanceof ServerPlayer ap) Fx.cutscene(ap, 1);
            Fx.shockwave(sl, c); Fx.shockwave(sl, c.add(0, 0.8, 0)); Fx.shockwave(sl, c.add(0, 1.6, 0));
            Fx.debrisRing(sl, att.position(), 48, 0.9); Fx.debris(sl, att.position(), 60, 2.0, 0.8);
            Fx.dcAura(sl, p.position()); Fx.shake(p, 14);
            Fx.play(sl, p.position(), ModSounds.DC_HIT, 1f, 1f); Fx.play(sl, p.position(), ModSounds.VOICE_DC, 1f, 1f);
        }
        s.counterUntil = 0;
        return true;
    }

    // ---------- per-tick ----------
    private static void slideTick(ServerPlayer p, PS s, ServerLevel sl, float dmg) {
        if (s.spin <= 0) return;
        push(p, new Vec3(s.spinDir.x * s.spinSpeed, p.getDeltaMovement().y, s.spinDir.z * s.spinSpeed));
        for (LivingEntity e : near(p, 1.2)) hurt(p, e, dmg);
        Fx.burst(sl, p.position().add(0, 0.3, 0), 3, 0.3);
        s.spin--;
    }

    public static void tick(ServerPlayer p) {
        PS s = st(p);
        ServerLevel sl = (ServerLevel) p.level();
        long n = now(p);
        boolean g = p.onGround();
        switch (s.mode) {
            case SONIC -> {
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 10, 2, false, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 10, 1, false, false, false));
                p.resetFallDistance();
                if (s.boosting) {
                    s.gauge -= 1.0f;
                    if (s.gauge <= 0) { s.gauge = 0; s.boosting = false; }
                    else {
                        Vec3 look = flatLook(p);
                        boolean drift = p.isShiftKeyDown(); // drift: wide, momentum-keeping arc instead of snapping to the camera
                        double blend = drift ? 0.08 : 0.35;
                        Vec3 cur = s.boostDir.lengthSqr() < 1e-6 ? look : s.boostDir;
                        Vec3 nd = cur.scale(1 - blend).add(look.scale(blend)).normalize();
                        if (nd.lengthSqr() < 1e-6) nd = look;
                        s.boostDir = nd;
                        double sp = drift ? 1.0 : 0.9;
                        push(p, new Vec3(nd.x * sp, p.getDeltaMovement().y, nd.z * sp));
                        if (drift) Fx.burst(sl, p.position().add(0, 0.1, 0), 6, 0.3);
                        for (LivingEntity e : near(p, 1.3)) hurt(p, e, 3f);
                        Fx.trail(sl, p.position().add(0, 0.8, 0));
                    }
                } else { s.gauge = Math.min(100f, s.gauge + 0.4f); s.boostDir = Vec3.ZERO; }
                if (s.lsd > 0) { // Light Speed Dash
                    push(p, s.lsdDir.scale(2.4));
                    for (LivingEntity e : near(p, 1.6)) hurt(p, e, 4f);
                    Fx.trail(sl, p.position().add(0, 1, 0));
                    if (--s.lsd == 0) push(p, s.lsdDir.scale(0.5));
                }
                if (n % 5 == 0) p.sendOverlayMessage(Component.literal("Rings " + s.rings + "   Boost " + (int) s.gauge));
                slideTick(p, s, sl, 3f);
                if (g && s.pounding) { // stomp landing
                    s.pounding = false;
                    for (LivingEntity e : near(p, 2.5)) hurt(p, e, 4f);
                    Fx.burst(sl, p.position().add(0, 0.2, 0), 30, 0.9);
                }
                if (s.homing != null) {
                    Entity e = sl.getEntity(s.homing);
                    if (!(e instanceof LivingEntity t) || !t.isAlive() || s.homingT-- <= 0) s.homing = null;
                    else {
                        Vec3 to = t.getBoundingBox().getCenter().subtract(p.position().add(0, 0.9, 0));
                        if (to.length() < 1.8) { hurt(p, t, 5f); push(p, new Vec3(0, 0.7, 0)); Fx.burst(sl, t.position().add(0, 1, 0), 25, 0.4); s.homing = null; }
                        else push(p, to.normalize().scale(1.6));
                    }
                }
            }
            case MARIO -> {
                p.resetFallDistance(); // placeholder; stomp below uses a per-tick fall check
                if (s.wedges < 8 && n - s.lastHurt > 200 && n % 100 == 0) s.wedges++; // slow recovery
                if (n % 5 == 0) p.sendOverlayMessage(Component.literal("Power " + "\u25A0".repeat(s.wedges) + "\u25A1".repeat(8 - s.wedges)));
                if (s.pounding) {
                    if (s.poundWait > 0) { push(p, Vec3.ZERO); if (--s.poundWait == 0) push(p, new Vec3(0, -2.0, 0)); if (g) s.pounding = false; }
                    else if (g) { // ground pound shockwave
                        s.pounding = false; s.lastLand = n;
                        for (LivingEntity e : near(p, 3)) { hurt(p, e, 5f); push(e, new Vec3(0, 0.6, 0)); }
                        Fx.burst(sl, p.position().add(0, 0.2, 0), 40, 1.0); Fx.play(sl, p.position(), ModSounds.MARIO_POUND_LAND, 1f, 1f);
                    }
                }
                if (s.dive > 0) { for (LivingEntity e : near(p, 1.3)) hurt(p, e, 3f); s.dive--; }
                slideTick(p, s, sl, 3f);
                if (!g && p.getDeltaMovement().y < -0.3) { // stomp on a head
                    AABB feet = p.getBoundingBox().move(0, -0.7, 0);
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, feet, x -> x != p && x.isAlive() && !(x instanceof StandEntity))) {
                        hurt(p, e, 4f); push(p, new Vec3(0, 0.8, 0)); s.pounding = false;
                        Fx.play(sl, p.position(), ModSounds.MARIO_STOMP, 1f, 1f);
                        break;
                    }
                }
                if (g && p.getDeltaMovement().y <= 0 && !s.pounding) s.lastLand = Math.max(s.lastLand, n - 1);
                if (s.wingUntil != 0 && n >= s.wingUntil) endWing(p, s);
            }
            case SAITAMA -> {
                if (n % 10 == 0 && s.ult != s.lastSentUlt) { s.lastSentUlt = s.ult; StandManager.sync(p); }
                if (n < s.counterUntil && n % 2 == 0) Fx.dcAura(sl, p.position()); // Death Counter stance
                barrageTick(p, s, sl);
                blockTick(p, s, sl, n);
            }
            default -> { }
        }
    }
}
