package com.standarts.stand;

import com.standarts.fx.Fx;
import com.standarts.modes.ModeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ability 2: stab the target, launch them upward, stand goes above and smashes them to the ground. */
public final class LaunchSmash implements AbilityRun {
    private int t = 0;
    private boolean done;
    private LivingEntity target;
    private Vec3 dir = Vec3.ZERO;

    @Override
    public void tick(StandEntity s, ServerPlayer o) {
        ServerLevel sl = (ServerLevel) o.level();
        if (t == 0) {
            target = ModeManager.frontTarget(o, 5.0);
            if (target == null) { done = true; return; }
            Vec3 d = target.position().subtract(o.position());
            dir = new Vec3(d.x, 0, d.z).normalize();
        }
        if (target == null || !target.isAlive()) { done = true; return; }
        Vec3 tp = target.position();
        float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);

        if (t < 10) { // STAB
            s.place(tp.subtract(dir.scale(1.4)), yaw);
            s.play("stand_stab", t);
            if (t == 6) {
                target.invulnerableTime = 0;
                ModeManager.hurt(o, target, 4f);
                ModeManager.push(target, new Vec3(0, 1.5, 0).add(dir.scale(0.1)));
                Fx.burst(sl, target.getBoundingBox().getCenter(), 20, 0.4);
                Fx.ora(sl, target.getBoundingBox().getCenter());
                Fx.play(sl, tp, com.standarts.fx.ModSounds.INDIV_STAB, 1f, 1f);
            }
        } else if (t < 26) { // RISE
            s.place(tp.add(0, 2.6, 0), yaw);
            s.play("stand_raise", t - 10);
        } else { // SMASH
            s.place(tp.add(0, 2.6, 0), yaw);
            s.play("stand_smash", t - 26);
            if (t == 26) ModeManager.push(target, new Vec3(0, -2.8, 0));
            if ((t > 28 && target.onGround()) || t > 70) {
                target.invulnerableTime = 0;
                ModeManager.hurt(o, target, 6f);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3.5),
                        x -> x != o && x != target && x.isAlive() && !(x instanceof StandEntity))) {
                    ModeManager.hurt(o, e, 3f);
                    ModeManager.push(e, e.position().subtract(tp).normalize().scale(0.8).add(0, 0.5, 0));
                }
                Fx.burst(sl, tp.add(0, 0.2, 0), 60, 1.2);
                Fx.debrisRing(sl, tp, 24, 0.6); Fx.shockwave(sl, tp.add(0, 0.2, 0)); Fx.shake(o, 8);
                Fx.play(sl, tp, com.standarts.fx.ModSounds.INDIV_SMASH, 1f, 1f);
                done = true;
            }
        }
        t++;
    }

    @Override public boolean done() { return done; }
}
