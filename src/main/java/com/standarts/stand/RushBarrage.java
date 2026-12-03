package com.standarts.stand;

import com.standarts.fx.Fx;
import com.standarts.modes.ModeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ability 1: rapid punch barrage in front of the owner. */
public final class RushBarrage implements AbilityRun {
    private int t = 0;

    @Override
    public void tick(StandEntity s, ServerPlayer o) {
        ServerLevel sl = (ServerLevel) o.level();
        Vec3 look = o.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        s.place(o.position().add(flat.scale(1.3)).add(0, 0.1, 0), o.getYRot());
        s.play("stand_rush", t);
        Fx.fists(sl, s.position().add(flat.scale(0.9)).add(0, 1.2, 0), 3); // afterimage fists
        if (t == 0) { Fx.shockwave(sl, s.position().add(0, 0.2, 0)); Fx.flash(o);
            Fx.play(sl, s.position(), com.standarts.fx.ModSounds.INDIV_BARRAGE, 1f, 1f); Fx.play(sl, s.position(), com.standarts.fx.ModSounds.VOICE_ORA, 1f, 1f); }
        if (t % 2 == 0) {
            LivingEntity target = ModeManager.frontTarget(o, 4.5);
            if (target != null) {
                target.invulnerableTime = 0;
                ModeManager.hurt(o, target, 1.5f);
                ModeManager.push(target, look.scale(0.08).add(0, 0.02, 0));
                Fx.burst(sl, target.getBoundingBox().getCenter(), 6, 0.3);
                Fx.ora(sl, target.getBoundingBox().getCenter());
            }
            Fx.play(sl, s.position(), com.standarts.fx.ModSounds.INDIV_HIT, 0.9f, 0.9f + (t % 6) * 0.05f);
        }
        t++;
    }

    @Override public boolean done() { return t >= 50; }
}
