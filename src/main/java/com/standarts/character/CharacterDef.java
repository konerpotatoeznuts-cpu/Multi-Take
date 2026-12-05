package com.standarts.character;

import net.minecraft.server.level.ServerPlayer;

/**
 * One playable OC. To add a character: add a CharacterDef in Characters.java (id, name, stand name, user, type, color,
 * short description, ability lines for the menu, ready=true, and hooks for what happens when it is chosen / dropped).
 */
public record CharacterDef(String id, String name, String standName, String user, String type, int color,
                           String blurb, String[] abilities, boolean ready, Hooks hooks) {

    public interface Hooks {
        default void onSelect(ServerPlayer p) { }
        default void onDeselect(ServerPlayer p) { }
    }
}
