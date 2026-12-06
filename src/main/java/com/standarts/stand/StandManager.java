package com.standarts.stand;

import com.standarts.StandArtsMod;
import com.standarts.modes.ModeManager;
import com.standarts.net.SyncPayload;
import java.util.HashMap;
import net.minecraft.network.chat.Component;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class StandManager {
    private static final Map<UUID, UUID> STANDS = new HashMap<>();

    public static StandEntity get(ServerPlayer p) {
        UUID id = STANDS.get(p.getUUID());
        if (id == null || !(p.level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(id);
        return e instanceof StandEntity s && s.isAlive() ? s : null;
    }

    public static void toggle(ServerPlayer p) {
        StandEntity s = get(p);
        if (s == null && !com.standarts.character.Characters.isSelected(p, "digital_world")) { // summoning needs the character
            p.sendOverlayMessage(Component.literal("Choose a character first: press J or /character select digital_world"));
            return;
        }
        if (s != null) {
            if (p.level() instanceof ServerLevel dl) com.standarts.fx.Fx.summon(dl, s.position(), false);
            s.discard();
            STANDS.remove(p.getUUID());
        } else if (p.level() instanceof ServerLevel sl) {
            StandEntity n = new StandEntity(StandArtsMod.STAND, sl);
            n.setOwner(p.getUUID());
            n.setPos(p.getX(), p.getY(), p.getZ());
            sl.addFreshEntity(n);
            com.standarts.fx.Fx.summon(sl, p.position());
            com.standarts.fx.Fx.banner(p, 1);
            com.standarts.fx.Fx.shake(p, 3);
            STANDS.put(p.getUUID(), n.getUUID());
        }
        sync(p);
    }

    /** which: 0 = rush barrage, 1 = launch + smash */
    public static void ability(ServerPlayer p, int which) {
        StandEntity s = get(p);
        if (com.standarts.modes.ModeManager.isStunned(p)) return; // ragdolled / stunned
        if (s == null || s.busy()) return;
        if (which == 0 && ModeManager.cd(p, "rush", 60)) { s.start(new RushBarrage()); p.sendOverlayMessage(Component.literal("Indiv Barrage")); }
        if (which == 1 && ModeManager.cd(p, "launch", 100)) { s.start(new LaunchSmash()); p.sendOverlayMessage(Component.literal("Nice Guts...")); }
    }

    private static final Map<UUID, Integer> M1_STEP = new HashMap<>();
    private static final Map<UUID, Long> M1_LAST = new HashMap<>();

    /** Stand M1: left-click punch chain (4 hits; restarts after a short pause). */
    public static void m1(ServerPlayer p) {
        StandEntity s = get(p);
        if (com.standarts.modes.ModeManager.isStunned(p)) return; // ragdolled / stunned
        if (s == null || s.busy() || !ModeManager.cd(p, "stm1", 5)) return;
        long n = ModeManager.now(p);
        int step = (n - M1_LAST.getOrDefault(p.getUUID(), -99L) <= 20) ? M1_STEP.getOrDefault(p.getUUID(), 0) % 4 + 1 : 1;
        M1_STEP.put(p.getUUID(), step);
        M1_LAST.put(p.getUUID(), n);
        s.start(new StandPunch(step));
    }

    public static void remove(ServerPlayer p) {
        StandEntity s = get(p);
        if (s != null) s.discard();
        STANDS.remove(p.getUUID());
    }

    public static void sync(ServerPlayer p) {
        ServerPlayNetworking.send(p, new SyncPayload(get(p) != null, ModeManager.mode(p).ordinal(), ModeManager.awakened(p), ModeManager.ult(p)));
    }
}
