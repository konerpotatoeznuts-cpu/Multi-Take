package com.standarts.modes;

import com.standarts.fx.Fx;
import com.standarts.fx.ModSounds;
import com.standarts.stand.StandEntity;
import com.standarts.stand.StandManager;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Signature technique "Insert Coin": a 10-block zone follows the rules of a chosen game for ~15 seconds (limited use).
 * Games: 0 Sonic, 1 Mario, 2 Saitama (Battleground), 3 Tetris, 4 RPG (turn-based). Names live in GameItems.COIN_GAMES.
 */
public final class InsertCoin {
    private static final double R = 10.0;
    private static final int LEN = 300;
    private static final int[][][] SHAPES = {
        {{-1, 0}, {0, 0}, {1, 0}, {2, 0}}, {{0, 0}, {1, 0}, {0, 1}, {1, 1}}, {{-1, 0}, {0, 0}, {1, 0}, {0, 1}},
        {{0, 0}, {1, 0}, {-1, 1}, {0, 1}}, {{-1, 0}, {0, 0}, {0, 1}, {1, 1}}, {{-1, 0}, {0, 0}, {1, 0}, {-1, 1}}, {{-1, 0}, {0, 0}, {1, 0}, {1, 1}}};
    private static final int[] COLORS = {0x00FFFF, 0xFFFF00, 0xAA00FF, 0x39FF14, 0xFF2020, 0x2060FF, 0xFF8C1A};

    private static final class Piece { Vec3 pos; int shape; }
    private static final class Zone {
        UUID caster; ServerLevel level; Vec3 c; int game, age; Vec3 mark; int markAge;
        final List<Piece> pieces = new ArrayList<>();
    }
    private static final List<Zone> ZONES = new ArrayList<>();

    public static void start(ServerPlayer p, int game) {
        if (game < 0 || game >= GameItems.COIN_GAMES.length) return;
        if (StandManager.get(p) == null) { p.sendOverlayMessage(Component.literal("Summon Digital World first")); return; }
        if (!ModeManager.cd(p, "coin", 6000)) { p.sendOverlayMessage(Component.literal("Insert Coin isn't ready")); return; }
        GameItems.drain(p, 8);
        Zone z = new Zone();
        z.caster = p.getUUID(); z.level = (ServerLevel) p.level(); z.c = p.position(); z.game = game;
        ZONES.add(z);
        banner(z, 0);
        Fx.play(z.level, z.c, ModSounds.INDIV_SUMMON, 1f, 0.7f);
        Fx.shake(p, 8);
    }

    private static void banner(Zone z, int id) {
        for (ServerPlayer sp : z.level.players()) if (sp.position().distanceTo(z.c) < 48) Fx.banner(sp, id);
    }

    private static void neon(Zone z, double x, double y, double zz, int color, int n) {
        z.level.sendParticles(new DustParticleOptions(color, 1.2f), x, y, zz, n, 0.05, 0.05, 0.05, 0.0);
    }

    private static void eff(LivingEntity e, Holder<MobEffect> m, int ticks, int amp) {
        e.addEffect(new MobEffectInstance(m, ticks, amp, false, false, false));
    }

    public static void tick(MinecraftServer server) {
        Iterator<Zone> it = ZONES.iterator();
        while (it.hasNext()) {
            Zone z = it.next();
            z.age++;
            ServerPlayer c = server.getPlayerList().getPlayer(z.caster);
            if (c == null || z.age > LEN) {
                banner(z, 2);
                Fx.glitch(z.level, z.c.add(0, 1, 0)); Fx.shockwave(z.level, z.c);
                it.remove();
                continue;
            }
            visuals(z);
            if (z.age == 25) banner(z, 1);
            List<LivingEntity> in = z.level.getEntitiesOfClass(LivingEntity.class, new AABB(z.c, z.c).inflate(R, 6, R),
                    e -> e.isAlive() && !(e instanceof StandEntity) && e.position().distanceTo(z.c) <= R);
            switch (z.game) {
                case 0 -> sonic(z, c, in);
                case 1 -> mario(z, c, in);
                case 2 -> saitama(z, c, in);
                case 3 -> tetris(z, c, in);
                default -> rpg(z, c, in);
            }
        }
    }

    private static List<LivingEntity> foes(List<LivingEntity> in, ServerPlayer c) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : in) if (e != c) out.add(e);
        return out;
    }

    private static LivingEntity pick(Zone z, List<LivingEntity> f) { return f.isEmpty() ? null : f.get(z.level.getRandom().nextInt(f.size())); }

    /** Neon border, pillars and a scanning floor line: the "arcade cabinet" look. */
    private static void visuals(Zone z) {
        if (z.age % 2 == 0) {
            for (int i = 0; i < 28; i++) {
                double a = i * 2 * Math.PI / 28 + z.age * 0.04;
                neon(z, z.c.x + R * Math.cos(a), z.c.y + 0.15, z.c.z + R * Math.sin(a), i % 2 == 0 ? 0x39FF14 : 0x00FFFF, 1);
            }
        }
        if (z.age % 4 == 0) {
            for (int k = 0; k < 4; k++) {
                double a = k * Math.PI / 2 + z.age * 0.02;
                for (int h = 0; h < 7; h++) neon(z, z.c.x + R * Math.cos(a), z.c.y + 0.4 + h, z.c.z + R * Math.sin(a), 0xFF00FF, 1);
            }
        }
        double sx = z.c.x - R + (z.age * 0.5) % (2 * R);
        for (double dz = -R; dz <= R; dz += 1.0) if (Math.hypot(sx - z.c.x, dz) <= R) neon(z, sx, z.c.y + 0.12, z.c.z + dz, 0x00FFFF, 1);
    }

    private static void sonic(Zone z, ServerPlayer c, List<LivingEntity> in) {
        if (z.age % 20 == 0) for (LivingEntity e : in) eff(e, MobEffects.SPEED, 40, e == c ? 6 : 3);
        List<LivingEntity> f = foes(in, c);
        if (z.age % 60 == 0) { // spring pads launch a random opponent
            LivingEntity e = pick(z, f);
            if (e != null) { ModeManager.push(e, new Vec3(0, 1.7, 0)); Fx.burst(z.level, e.position(), 20, 0.5); Fx.play(z.level, e.position(), ModSounds.MARIO_JUMP, 1f, 1.6f); }
        }
        if (z.age % 4 == 0) z.level.sendParticles(new DustParticleOptions(0xFFD700, 1.5f), z.c.x, z.c.y + 3, z.c.z, 6, 6, 2, 6, 0.0); // ring rain
        if (z.age % 40 == 0) ModeManager.addRings(c, 3);
    }

    private static void mario(Zone z, ServerPlayer c, List<LivingEntity> in) {
        if (z.age % 20 == 0) for (LivingEntity e : in) { eff(e, MobEffects.JUMP_BOOST, 40, 3); eff(e, MobEffects.SLOW_FALLING, 40, 0); }
        List<LivingEntity> f = foes(in, c);
        if (z.age % 40 == 0) { LivingEntity e = pick(z, f); if (e != null) { z.mark = e.position(); z.markAge = 0; } }
        if (z.mark != null) { // Thwomp: telegraph, then slam
            z.markAge++;
            if (z.markAge % 2 == 0) for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; neon(z, z.mark.x + 2.5 * Math.cos(a), z.mark.y + 0.15, z.mark.z + 2.5 * Math.sin(a), 0xFF2020, 1); }
            if (z.markAge == 16) {
                for (LivingEntity e : f) if (e.position().distanceTo(z.mark) <= 2.5) { ModeManager.hurt(c, e, 6f); ModeManager.push(e, new Vec3(0, 0.7, 0)); }
                Fx.debris(z.level, z.mark, 24, 1.4, 0.7); Fx.shockwave(z.level, z.mark.add(0, 0.2, 0));
                Fx.play(z.level, z.mark, ModSounds.MARIO_POUND_LAND, 1f, 0.9f); Fx.shake(c, 5);
                z.mark = null;
            }
        }
    }

    private static void saitama(Zone z, ServerPlayer c, List<LivingEntity> in) {
        List<LivingEntity> f = foes(in, c);
        if (z.age % 20 == 0) {
            for (LivingEntity e : f) { eff(e, MobEffects.SLOWNESS, 40, 0); eff(e, MobEffects.WEAKNESS, 40, 0); }
            eff(c, MobEffects.STRENGTH, 40, 1); eff(c, MobEffects.SPEED, 40, 1);
            ModeManager.addUlt(c, 2);
        }
        if (z.age % 50 == 0) { // the ground cracks under an opponent
            LivingEntity e = pick(z, f);
            if (e != null) {
                ModeManager.hurt(c, e, e.getMaxHealth() * 0.03f);
                Fx.debrisRing(z.level, e.position(), 24, 0.7); Fx.shockwave(z.level, e.position().add(0, 0.3, 0));
                Fx.play(z.level, e.position(), ModSounds.BIG_IMPACT, 0.7f, 1.1f);
            }
        }
    }

    private static void tetris(Zone z, ServerPlayer c, List<LivingEntity> in) {
        var rng = z.level.getRandom();
        if (z.age % 25 == 0 && z.pieces.size() < 6) {
            Piece pc = new Piece();
            pc.shape = rng.nextInt(SHAPES.length);
            pc.pos = new Vec3(z.c.x + (rng.nextDouble() - 0.5) * R * 1.6, z.c.y + 14, z.c.z + (rng.nextDouble() - 0.5) * R * 1.6);
            z.pieces.add(pc);
        }
        Iterator<Piece> it = z.pieces.iterator();
        while (it.hasNext()) {
            Piece pc = it.next();
            pc.pos = pc.pos.add(0, -0.7, 0);
            for (int[] cell : SHAPES[pc.shape])
                z.level.sendParticles(new DustParticleOptions(COLORS[pc.shape], 1.8f), pc.pos.x + cell[0], pc.pos.y + cell[1], pc.pos.z, 6, 0.3, 0.3, 0.3, 0.0);
            int gy = z.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(pc.pos.x), (int) Math.floor(pc.pos.z));
            if (pc.pos.y <= gy + 1.0) {
                for (LivingEntity e : in) if (e != c && Math.hypot(e.getX() - pc.pos.x, e.getZ() - pc.pos.z) <= 2.4) { ModeManager.hurt(c, e, 8f); ModeManager.push(e, new Vec3(0, 0.6, 0)); }
                Vec3 land = new Vec3(pc.pos.x, gy, pc.pos.z);
                Fx.debris(z.level, land, 20, 1.4, 0.6); Fx.shockwave(z.level, land.add(0, 0.2, 0));
                Fx.play(z.level, land, ModSounds.MARIO_POUND_LAND, 0.8f, 1.2f);
                it.remove();
            }
        }
    }

    private static void rpg(Zone z, ServerPlayer c, List<LivingEntity> in) {
        List<LivingEntity> f = foes(in, c);
        if (z.age % 10 == 0) for (LivingEntity e : f) { eff(e, MobEffects.SLOWNESS, 20, 6); eff(e, MobEffects.WEAKNESS, 20, 1); }
        if (z.age % 6 == 0) for (LivingEntity e : f) neon(z, e.getX(), e.getY() + 2.2 + (z.age % 24) * 0.02, e.getZ(), 0xFFD700, 2); // ATB gauge sparks
        if (z.age == 240) { // Limit Break
            banner(z, 3);
            for (LivingEntity e : f) { e.invulnerableTime = 0; ModeManager.hurt(c, e, e.getMaxHealth() * 0.35f); ModeManager.push(e, new Vec3(0, 1.0, 0)); }
            Fx.rays(z.level, z.c.add(0, 1.5, 0), 40); Fx.shockwave(z.level, z.c.add(0, 0.5, 0)); Fx.shockwave(z.level, z.c.add(0, 1.5, 0));
            Fx.flash(c); Fx.shake(c, 14); Fx.play(z.level, z.c, ModSounds.SERIOUS_PUNCH, 1f, 1.2f);
        }
    }
}
