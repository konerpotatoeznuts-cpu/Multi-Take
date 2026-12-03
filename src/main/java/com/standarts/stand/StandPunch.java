package com.standarts.stand;

import com.standarts.fx.Fx;
import com.standarts.modes.ModeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Stand M1: one punch of a 4-hit chain (2, 2, 3, 4 damage; the 4th knocks back). Animations: stand_m1_1..4.json */
public final class StandPunch implements AbilityRun {
    private static final float[] DMG = {2f, 2f, 3f, 4f};
    private final int step;
    private int t = 0;

    public StandPunch(int step) { this.step = step; }

    @Override
    public void tick(StandEntity s, ServerPlayer o) {
        ServerLevel sl = (ServerLevel) o.level();
        Vec3 look = o.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        s.place(o.position().add(flat.scale(1.2)).add(0, 0.1, 0), o.getYRot());
        s.play("stand_m1_" + step, t);
        if (t == 3) {
            LivingEntity target = ModeManager.frontTarget(o, 4.0);
            if (target != null) {
                target.invulnerableTime = 0;
                ModeManager.hurt(o, target, DMG[step - 1]);
                if (step == 4) ModeManager.push(target, flat.scale(1.2).add(0, 0.4, 0));
                Fx.burst(sl, target.getBoundingBox().getCenter(), step == 4 ? 20 : 6, 0.3);
                Fx.ora(sl, target.getBoundingBox().getCenter());
                if (step == 4) Fx.shockwave(sl, target.getBoundingBox().getCenter());
            }
            Fx.play(sl, s.position(), com.standarts.fx.ModSounds.INDIV_M1, 1f, 0.85f + 0.1f * step);
        }
        t++;
    }

    @Override public boolean done() { return t >= 7; }
}
