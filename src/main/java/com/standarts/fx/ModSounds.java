package com.standarts.fx;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Custom sound events. Files: assets/standarts/sounds/<name>.ogg, mapped in assets/standarts/sounds.json (same names). */
public final class ModSounds {
    public static SoundEvent AWAKEN, BIG_IMPACT, DC_HIT, DC_STANCE, FINISHER, HIT_CONFIRM, INDIV_BARRAGE, INDIV_DISMISS, INDIV_HIT, INDIV_M1, INDIV_SMASH, INDIV_STAB, INDIV_SUMMON, MARIO_CAP, MARIO_DIVE, MARIO_JUMP, MARIO_KICK, MARIO_LONGJUMP, MARIO_POUND_LAND, MARIO_POUND_SPIN, MARIO_PUNCH, MARIO_STOMP, MARIO_WALLKICK, OMNI, SAI_CP, SAI_DASH, SAI_M1, SAI_NP, SAI_SHOVE, SAI_UPPER, SERIOUS_PUNCH, SHOCKWAVE, SONIC_BOOST, SONIC_HOMING, SONIC_LSD, SONIC_QUICKSTEP, SONIC_RING, SONIC_RING_LOSS, SONIC_SLIDE, SONIC_STOMP, TABLE_FLIP, VOICE_DC, VOICE_ORA, VOICE_SERIOUS, VOICE_SUMMON;

    private static SoundEvent reg(String name) {
        Identifier id = Identifier.fromNamespaceAndPath("standarts", name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void register() {
        AWAKEN = reg("awaken");
        BIG_IMPACT = reg("big_impact");
        DC_HIT = reg("dc_hit");
        DC_STANCE = reg("dc_stance");
        FINISHER = reg("finisher");
        HIT_CONFIRM = reg("hit_confirm");
        INDIV_BARRAGE = reg("indiv_barrage");
        INDIV_DISMISS = reg("indiv_dismiss");
        INDIV_HIT = reg("indiv_hit");
        INDIV_M1 = reg("indiv_m1");
        INDIV_SMASH = reg("indiv_smash");
        INDIV_STAB = reg("indiv_stab");
        INDIV_SUMMON = reg("indiv_summon");
        MARIO_CAP = reg("mario_cap");
        MARIO_DIVE = reg("mario_dive");
        MARIO_JUMP = reg("mario_jump");
        MARIO_KICK = reg("mario_kick");
        MARIO_LONGJUMP = reg("mario_longjump");
        MARIO_POUND_LAND = reg("mario_pound_land");
        MARIO_POUND_SPIN = reg("mario_pound_spin");
        MARIO_PUNCH = reg("mario_punch");
        MARIO_STOMP = reg("mario_stomp");
        MARIO_WALLKICK = reg("mario_wallkick");
        OMNI = reg("omni");
        SAI_CP = reg("sai_cp");
        SAI_DASH = reg("sai_dash");
        SAI_M1 = reg("sai_m1");
        SAI_NP = reg("sai_np");
        SAI_SHOVE = reg("sai_shove");
        SAI_UPPER = reg("sai_upper");
        SERIOUS_PUNCH = reg("serious_punch");
        SHOCKWAVE = reg("shockwave");
        SONIC_BOOST = reg("sonic_boost");
        SONIC_HOMING = reg("sonic_homing");
        SONIC_LSD = reg("sonic_lsd");
        SONIC_QUICKSTEP = reg("sonic_quickstep");
        SONIC_RING = reg("sonic_ring");
        SONIC_RING_LOSS = reg("sonic_ring_loss");
        SONIC_SLIDE = reg("sonic_slide");
        SONIC_STOMP = reg("sonic_stomp");
        TABLE_FLIP = reg("table_flip");
        VOICE_DC = reg("voice_dc");
        VOICE_ORA = reg("voice_ora");
        VOICE_SERIOUS = reg("voice_serious");
        VOICE_SUMMON = reg("voice_summon");
    }
}
