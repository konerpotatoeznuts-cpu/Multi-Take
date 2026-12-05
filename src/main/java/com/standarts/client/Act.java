package com.standarts.client;

import org.lwjgl.glfw.GLFW;

/** Every rebindable action. Defaults are what the user asked for; all can be changed in the Stand Arts Controls screen. */
public enum Act {
    SUMMON("Summon / Dismiss Digital World", GLFW.GLFW_KEY_G),
    BARRAGE("Indiv Barrage", GLFW.GLFW_KEY_E),
    NICE_GUTS("Nice Guts...", GLFW.GLFW_KEY_T),
    MENU("Game Menu", GLFW.GLFW_KEY_B),
    DASH("Dash / Quick Step", GLFW.GLFW_KEY_Q),
    ULT("Ultimate (Awaken / Light Speed Dash)", GLFW.GLFW_KEY_R),
    SKILL1("Sonic/Mario Skill 1", GLFW.GLFW_KEY_Z),
    SKILL2("Sonic/Mario Skill 2", GLFW.GLFW_KEY_X),
    SKILL3("Sonic/Mario Skill 3", GLFW.GLFW_KEY_C),
    SKILL4("Sonic/Mario Skill 4", GLFW.GLFW_KEY_V),
    MOVE1("Saitama Move 1", GLFW.GLFW_KEY_1),
    MOVE2("Saitama Move 2", GLFW.GLFW_KEY_2),
    MOVE3("Saitama Move 3", GLFW.GLFW_KEY_3),
    MOVE4("Saitama Move 4", GLFW.GLFW_KEY_4),
    ITEMS("Game Items Menu", GLFW.GLFW_KEY_Y),
    COIN("Insert Coin (technique)", GLFW.GLFW_KEY_I),
    CHARACTERS("Character Menu", GLFW.GLFW_KEY_J),
    BLOCK("Saitama Block (hold)", GLFW.GLFW_KEY_F);

    public final String label;
    public final int defaultKey;

    Act(String label, int defaultKey) { this.label = label; this.defaultKey = defaultKey; }
}
