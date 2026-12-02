package com.standarts.modes;

public enum GameMode {
    NONE("None"), SONIC("Sonic (Generations style)"), MARIO("Mario (Super Mario 64)"), SAITAMA("Strongest Battlegrounds - Saitama");
    public final String display;
    GameMode(String d) { display = d; }
}
