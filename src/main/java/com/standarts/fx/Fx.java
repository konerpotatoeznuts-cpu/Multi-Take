package com.standarts.fx;

import com.standarts.net.FxPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** All visual/sound effects (server side; particles are sent to clients). Orange + dark grey is the signature palette. */
public final class Fx {
    public static final int ORANGE = 0xFF8C1A, GREY = 0x3A3A3A;

    // ---------- basic ----------
    /** Impact star (custom particle). */
    public static void hit(ServerLevel l, Vec3 p, int n) {
        l.sendParticles(ModParticles.HIT, p.x, p.y, p.z, n, 0.25, 0.25, 0.25, 0.0);
    }

    public static void burst(ServerLevel l, Vec3 p, int n, double spread) {
        hit(l, p, Math.max(1, Math.min(4, n / 12))); // every impact also gets the custom star
        l.sendParticles(new DustParticleOptions(ORANGE, 1.3f), p.x, p.y, p.z, n, spread, spread, spread, 0.05);
        l.sendParticles(new DustParticleOptions(GREY, 1.3f), p.x, p.y, p.z, n, spread, spread, spread, 0.05);
    }

    /** Streak glow for boosts and dashes. */
    public static void trail(ServerLevel l, Vec3 p) {
        l.sendParticles(ModParticles.TRAIL, p.x, p.y, p.z, 2, 0.15, 0.15, 0.15, 0.0);
    }

    /** Expanding ring for big punches. */
    public static void shockwave(ServerLevel l, Vec3 p) {
        play(l, p, ModSounds.SHOCKWAVE, 0.55f, 0.9f + l.getRandom().nextFloat() * 0.2f);
        l.sendParticles(ModParticles.SHOCKWAVE, p.x, p.y, p.z, 1, 0, 0, 0, 0.0);
    }

    // ---------- stand (YBA-style) ----------
    /** Summon / dismiss: sparkle burst, orange flames, menacing marks, double ring, light rays. */
    public static void summon(ServerLevel l, Vec3 p) { summon(l, p, true); }

    public static void summon(ServerLevel l, Vec3 p, boolean in) {
        play(l, p, in ? ModSounds.INDIV_SUMMON : ModSounds.INDIV_DISMISS, 1f, 1f);
        if (in) play(l, p, ModSounds.VOICE_SUMMON, 1f, 1f);
        l.sendParticles(ModParticles.SUMMON, p.x, p.y + 0.3, p.z, 24, 0.7, 0.4, 0.7, 0.1);
        l.sendParticles(ModParticles.FLAME, p.x, p.y + 0.2, p.z, 20, 0.6, 0.3, 0.6, 0.06);
        l.sendParticles(ModParticles.MENACE, p.x, p.y + 1.0, p.z, 8, 1.0, 0.8, 1.0, 0.02);
        l.sendParticles(ModParticles.SHOCKWAVE, p.x, p.y + 0.1, p.z, 1, 0, 0, 0, 0.0);
        l.sendParticles(ModParticles.SHOCKWAVE, p.x, p.y + 0.5, p.z, 1, 0, 0, 0, 0.0);
        rays(l, p.add(0, 0.2, 0), 14);
    }

    /** Idle stand aura. */
    public static void aura(ServerLevel l, Vec3 p) {
        l.sendParticles(ModParticles.FLAME, p.x, p.y + 0.9, p.z, 2, 0.35, 0.7, 0.35, 0.02);
    }

    /** "ORA!" comic text. */
    public static void ora(ServerLevel l, Vec3 p) {
        l.sendParticles(ModParticles.ORA, p.x, p.y + 0.3, p.z, 1, 0.5, 0.4, 0.5, 0.0);
    }

    /** Blocky fists (afterimages / swarms). */
    public static void fists(ServerLevel l, Vec3 c, int n) {
        l.sendParticles(ModParticles.FIST, c.x, c.y, c.z, n, 0.8, 0.6, 0.8, 0.12);
    }

    // ---------- Saitama ----------
    /** Purple Death Counter aura. */
    public static void dcAura(ServerLevel l, Vec3 p) {
        l.sendParticles(ModParticles.DCFLAME, p.x, p.y + 0.9, p.z, 5, 0.4, 0.8, 0.4, 0.03);
    }

    private static BlockState groundAt(ServerLevel l, Vec3 c) {
        BlockState st = l.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
        return st.isAir() ? Blocks.STONE.defaultBlockState() : st;
    }

    /** Chunks of the real ground flying up (uses the block under the target). */
    public static void debris(ServerLevel l, Vec3 c, int n, double spread, double up) {
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundAt(l, c)), c.x, c.y + 0.2, c.z, n, spread, 0.2, spread, up);
    }

    /** Ground chunks exploding outward in a ring. */
    public static void debrisRing(ServerLevel l, Vec3 c, int rays, double speed) {
        BlockParticleOption opt = new BlockParticleOption(ParticleTypes.BLOCK, groundAt(l, c));
        for (int i = 0; i < rays; i++) {
            double a = i * 2 * Math.PI / rays;
            l.sendParticles(opt, c.x, c.y + 0.3, c.z, 0, Math.cos(a), 0.35, Math.sin(a), speed);
        }
    }

    /** White light rays shooting in random directions. */
    public static void rays(ServerLevel l, Vec3 c, int n) {
        RandomSource r = l.getRandom();
        for (int i = 0; i < n; i++) {
            Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
            l.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 0, d.x, d.y, d.z, 1.6);
        }
    }

    public static void smoke(ServerLevel l, Vec3 p, int n) {
        l.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, n, 0.25, 0.25, 0.25, 0.02);
        l.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, Math.max(1, n / 2), 0.25, 0.25, 0.25, 0.02);
    }

    // ---------- screen effects (sent to one player) ----------
    public static void shake(ServerPlayer p, int strength) { ServerPlayNetworking.send(p, new FxPayload(3, strength)); }
    public static void flash(ServerPlayer p) { ServerPlayNetworking.send(p, new FxPayload(4, 0)); }
    /** 1 = Death Counter (kanji + fist), 2 = Omni-Directional (fist swarm). */
    public static void cutscene(ServerPlayer p, int kind) { ServerPlayNetworking.send(p, new FxPayload(kind, 0)); }

    // ---------- Saitama / combat feel ----------
    /** Cooldown for the HUD: slot 0-3 = moves, 4 = forward/back dash, 5 = side dash. */
    public static void cooldown(ServerPlayer p, int slot, int ticks) {
        ServerPlayNetworking.send(p, new FxPayload(9, slot * 100000 + Math.min(99999, ticks)));
    }

    /** Manga speed lines flashing over the owner's screen. */
    public static void speedLines(ServerPlayer p) { ServerPlayNetworking.send(p, new FxPayload(11, 0)); }

    /** Black Flash: black and red burst. */
    public static void blackFlash(ServerLevel l, Vec3 p) {
        pixels(l, p, 0x111111, 30, 0.5); pixels(l, p, 0xFF1010, 30, 0.5);
        shockwave(l, p);
    }

    // ---------- retro / Digital World ----------
    public static void pixels(ServerLevel l, Vec3 p, int color, int n, double spread) {
        l.sendParticles(new DustParticleOptions(color, 1.4f), p.x, p.y, p.z, n, spread, spread, spread, 0.0);
    }

    /** Magenta/cyan/lime pixel noise: lag, glitches, item spawns. */
    public static void glitch(ServerLevel l, Vec3 p) {
        pixels(l, p, 0xFF00FF, 14, 0.5); pixels(l, p, 0x00FFFF, 14, 0.5); pixels(l, p, 0x39FF14, 8, 0.5);
    }

    /** A ring with no sound (used for constant ambient effects). */
    public static void ringSilent(ServerLevel l, Vec3 p) {
        l.sendParticles(ModParticles.SHOCKWAVE, p.x, p.y, p.z, 1, 0, 0, 0, 0.0);
    }

    /** Digital World's idle look: three orbiting pixel cubes and a scanning ring at its feet. */
    public static void standAura(ServerLevel l, Vec3 pos, int tick) {
        int[] cols = {0x00FFFF, 0xFF00FF, 0x39FF14};
        for (int k = 0; k < 3; k++) {
            double a = tick * 0.15 + k * 2.0943951;
            double y = 0.4 + 0.9 * (0.5 + 0.5 * Math.sin(tick * 0.07 + k * 2.0));
            pixels(l, new Vec3(pos.x + Math.cos(a) * 0.95, pos.y + y, pos.z + Math.sin(a) * 0.95), cols[k], 1, 0.02);
        }
        if (tick % 20 == 0) ringSilent(l, pos.add(0, 0.1, 0));
    }

    /** Big retro banner on a player's screen: 0 INSERT COIN, 1 GAME START, 2 GAME OVER, 3 VICTORY. */
    public static void banner(ServerPlayer p, int id) { ServerPlayNetworking.send(p, new FxPayload(6, id)); }

    /** Signal meter value (0-100) for the HUD. */
    public static void signal(ServerPlayer p, int v) { ServerPlayNetworking.send(p, new FxPayload(5, v)); }

    /** Plays one of the mod's custom sounds (vol/pitch adjustable). */
    public static void play(ServerLevel l, Vec3 p, SoundEvent s, float vol, float pitch) {
        l.playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    public static void sound(ServerLevel l, Vec3 p, SoundEvent s, float pitch) {
        l.playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, 1.0f, pitch);
    }
}
