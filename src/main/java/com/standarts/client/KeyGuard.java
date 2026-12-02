package com.standarts.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * While one of our bindings is relevant, temporarily unbinds vanilla actions on the same key
 * (E inventory, T chat, Q drop, 1-4 hotbar...) and restores them afterwards, when a screen opens, or on exit.
 * Modifier keys (Shift/Ctrl/Alt) are never touched.
 */
final class KeyGuard {
    private static final Map<KeyMapping, String> saved = new HashMap<>();

    static void update(Minecraft mc, Set<Integer> codes) {
        boolean changed = false;
        Iterator<Map.Entry<KeyMapping, String>> it = saved.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<KeyMapping, String> e = it.next();
            InputConstants.Key orig = InputConstants.getKey(e.getValue());
            if (!codes.contains(orig.getValue())) { e.getKey().setKey(orig); it.remove(); changed = true; }
        }
        for (KeyMapping vm : mc.options.keyMappings) {
            if (saved.containsKey(vm) || vm.isUnbound()) continue;
            InputConstants.Key k = InputConstants.getKey(vm.saveString());
            if (k.getType() == InputConstants.Type.KEYSYM && codes.contains(k.getValue()) && !Keys.isModifier(k.getValue())) {
                saved.put(vm, vm.saveString());
                vm.setKey(InputConstants.UNKNOWN);
                changed = true;
            }
        }
        if (changed) KeyMapping.resetMapping();
    }

    static void restoreAll(Minecraft mc) { update(mc, Set.of()); }
}
