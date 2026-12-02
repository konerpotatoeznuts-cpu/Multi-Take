package com.standarts.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/** Raw keyboard polling. If a Minecraft update changes the window API, this is the one place to fix. */
public final class Keys {
    public static boolean down(int code) {
        return code >= 0 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), code);
    }

    public static String name(int code) {
        return code < 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString();
    }

    public static boolean isModifier(int c) { return c == 340 || c == 341 || c == 342 || c == 344 || c == 345 || c == 346; }
    public static boolean shift() { return down(340) || down(344); }
    public static boolean ctrl() { return down(341) || down(345); }
    public static boolean alt() { return down(342) || down(346); }
}
