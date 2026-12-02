package com.standarts.stand;

import net.minecraft.server.level.ServerPlayer;

/** A scripted stand ability that runs tick by tick on the server. */
public interface AbilityRun {
    void tick(StandEntity stand, ServerPlayer owner);
    boolean done();
}
