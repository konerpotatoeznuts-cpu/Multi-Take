package com.standarts.fx;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Custom particle types. Sprites: assets/standarts/textures/particle/*.png, definitions: assets/standarts/particles/*.json */
public final class ModParticles {
    public static SimpleParticleType HIT, TRAIL, SHOCKWAVE, SUMMON, FIST, ORA, MENACE, FLAME, DCFLAME;

    private static SimpleParticleType reg(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath("standarts", name), FabricParticleTypes.simple());
    }

    public static void register() {
        HIT = reg("hit");
        TRAIL = reg("trail");
        SHOCKWAVE = reg("shockwave");
        SUMMON = reg("summon");
        FIST = reg("fist");       // blocky fists (barrage afterimages, Consecutive Punches, Omni)
        ORA = reg("ora");         // "ORA!" comic text on barrage hits
        MENACE = reg("menace");   // floating menacing marks on summon
        FLAME = reg("flame");     // orange stand aura
        DCFLAME = reg("dcflame"); // purple Death Counter aura
    }
}
