package com.standarts.stand;

import com.standarts.fx.Fx;
import com.standarts.modes.ModeManager;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ability 1: Indiv Barrage - rapid punches hitting EVERYONE in front of the owner, with afterimage fists, ORA text and impact rays. */
public final class RushBarrage implements AbilityRun {
    private int t = 0;

    @Override
    public void tick(StandEntity s, ServerPlayer o) {
        ServerLevel sl = (ServerLevel) o.level();
        Vec3 look = o.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        s.place(o.position().add(flat.scale(1.3)).add(0, 0.1, 0), o.getYRot());
        s.play("stand_rush", t);
        Fx.fists(sl, s.position().add(flat.scale(0.9)).add(0, 1.2, 0), 4); // afterimage fists
        if (t == 0) {
            Fx.shockwave(sl, s.position().add(0, 0.2, 0)); Fx.flash(o); Fx.speedLines(o); Fx.shake(o, 4);
            Fx.play(sl, s.position(), com.standarts.fx.ModSounds.INDIV_BARRAGE, 1f, 1f);
            Fx.play(sl, s.position(), com.standarts.fx.ModSounds.VOICE_ORA, 1f, 1f);
        }
        if (t % 2 == 0) {
            List<LivingEntity> targets = ModeManager.targetsAhead(o, 4.5, 60);
            for (LivingEntity target : targets) {
                Vec3 c = target.getBoundingBox().getCenter();
                target.invulnerableTime = 0;
                ModeManager.hurt(o, target, 1.5f);
                ModeManager.push(target, look.scale(0.08).add(0, 0.02, 0));
                Fx.burst(sl, c, 6, 0.3); Fx.ora(sl, c);
                if (t % 4 == 0) { Fx.ora(sl, c); Fx.rays(sl, c, 6); }
            }
            if (!targets.isEmpty()) Fx.shake(o, 2);
            Fx.play(sl, s.position(), com.standarts.fx.ModSounds.INDIV_HIT, 0.9f, 0.9f + (t % 6) * 0.05f);
        }
        t++;
    }

    @Override public boolean done() { return t >= 50; }
}
