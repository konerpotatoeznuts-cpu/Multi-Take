package com.standarts.modes;

import com.standarts.fx.Fx;
import com.standarts.fx.ModSounds;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * Sub-ability "Game Items": materialize an item from the active game. Items are temporary (effects/powers that vanish when
 * they run out or when the game is switched off). Rarer items cost more stamina (food) and have longer cooldowns.
 * Running out of food = hunger penalty: violently hungry, then dizzy and sluggish, then a collapse.
 */
public final class GameItems {
    public record Item(String name, int cost, int cd, String rarity) {}

    /** Indexed by GameMode ordinal: 0 none, 1 Sonic, 2 Mario, 3 Saitama. */
    public static final Item[][] ITEMS = {
        {},
        {new Item("Ring Box", 2, 100, "Common"), new Item("Speed Shoes", 4, 300, "Uncommon"),
         new Item("Invincibility", 6, 600, "Rare"), new Item("Chaos Emerald", 10, 1200, "Legendary")},
        {new Item("Super Mushroom", 2, 100, "Common"), new Item("Fire Flower", 4, 300, "Uncommon"),
         new Item("Super Star", 6, 600, "Rare"), new Item("1-Up Mushroom", 10, 1200, "Legendary")},
        {new Item("Training Weights", 2, 100, "Common"), new Item("Energy Drink", 4, 300, "Uncommon"),
         new Item("Serious Orb", 10, 1200, "Legendary")}
    };

    /** Insert Coin zones (shared by client menu and server). */
    public static final String[] COIN_GAMES = {"Sonic - Speed Zone", "Mario - Mushroom Kingdom", "Saitama - Battleground",
        "Tetris - Block Rain", "RPG - Turn-Based Battle"};

    public static String[] labels(int mode) {
        if (mode < 1 || mode >= ITEMS.length) return new String[0];
        Item[] a = ITEMS[mode];
        String[] out = new String[a.length];
        for (int i = 0; i < a.length; i++) out[i] = a[i].name() + "  [" + a[i].rarity() + ", -" + a[i].cost() + " food]";
        return out;
    }

    private static void eff(ServerPlayer p, Holder<MobEffect> e, int ticks, int amp) {
        p.addEffect(new MobEffectInstance(e, ticks, amp));
    }

    public static void use(ServerPlayer p, int mode, int idx) {
        if (mode < 1 || mode >= ITEMS.length || idx < 0 || idx >= ITEMS[mode].length) return;
        Item it = ITEMS[mode][idx];
        if (!ModeManager.cd(p, "item" + mode + "_" + idx, it.cd())) {
            p.sendOverlayMessage(Component.literal(it.name() + " isn't ready"));
            return;
        }
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 c = p.position().add(0, 1, 0);
        switch (mode * 10 + idx) {
            case 10 -> ModeManager.addRings(p, 10);
            case 11 -> eff(p, MobEffects.SPEED, 400, 5);
            case 12 -> { eff(p, MobEffects.RESISTANCE, 300, 4); eff(p, MobEffects.GLOWING, 300, 0); }
            case 13 -> { ModeManager.addRings(p, 50); ModeManager.fillBoost(p); eff(p, MobEffects.SPEED, 600, 3); eff(p, MobEffects.REGENERATION, 200, 1); eff(p, MobEffects.GLOWING, 600, 0); }
            case 20 -> { ModeManager.addWedges(p, 4); eff(p, MobEffects.ABSORPTION, 600, 1); }
            case 21 -> ModeManager.fireFlower(p, 600);
            case 22 -> { eff(p, MobEffects.RESISTANCE, 300, 4); eff(p, MobEffects.SPEED, 300, 2); eff(p, MobEffects.GLOWING, 300, 0); }
            case 23 -> ModeManager.oneUp(p);
            case 30 -> eff(p, MobEffects.RESISTANCE, 600, 1);
            case 31 -> { eff(p, MobEffects.SPEED, 400, 3); eff(p, MobEffects.REGENERATION, 200, 1); }
            case 32 -> ModeManager.addUlt(p, 50);
            default -> { return; }
        }
        Fx.glitch(sl, c);
        Fx.burst(sl, c, 30, 0.6);
        Fx.play(sl, p.position(), ModSounds.MARIO_CAP, 0.9f, 0.8f + idx * 0.15f);
        p.sendOverlayMessage(Component.literal(it.name() + " (" + it.rarity() + ")"));
        drain(p, it.cost());
    }

    /** Hunger penalty: using the stand's power drains food. Low food = hungry, dizzy, then collapse. */
    public static void drain(ServerPlayer p, int cost) {
        var fd = p.getFoodData();
        int after = Math.max(0, fd.getFoodLevel() - cost);
        fd.setFoodLevel(after);
        if (after <= 6) eff(p, MobEffects.HUNGER, 600, 1);
        if (after <= 3) { eff(p, MobEffects.NAUSEA, 200, 0); eff(p, MobEffects.SLOWNESS, 200, 1); }
        if (after <= 0) {
            eff(p, MobEffects.SLOWNESS, 100, 6); eff(p, MobEffects.BLINDNESS, 80, 0); eff(p, MobEffects.WEAKNESS, 200, 2);
            p.sendOverlayMessage(Component.literal("\u00a7cCOLLAPSE - out of stamina!"));
        }
    }
}
