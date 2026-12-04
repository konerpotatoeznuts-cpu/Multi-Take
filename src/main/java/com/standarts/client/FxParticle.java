package com.standarts.client;

import com.standarts.fx.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * One configurable particle class for all custom VFX (grow/shrink, fade, sprite animation, spin, rise, full-bright).
 * Tweak the numbers in registerAll() to change how each effect behaves; change the PNGs to change how it looks.
 * (26.x API: SingleQuadParticle + Layer.bySprite; every sprite keeps one faint corner pixel so it counts as translucent.)
 */
public class FxParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final SingleQuadParticle.Layer layer;
    private final float startSize, endSize, spin;
    private final boolean animate;

    FxParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz,
               SpriteSet sprites, int life, float startSize, float endSize, boolean animate, float spin, float rise, boolean randomSprite) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.layer = SingleQuadParticle.Layer.bySprite(sprites.first());
        this.lifetime = life;
        this.startSize = startSize; this.endSize = endSize; this.animate = animate; this.spin = spin;
        this.gravity = 0f;
        this.hasPhysics = false;
        this.friction = 0.9f;
        this.xd = vx; this.yd = vy + rise; this.zd = vz;
        this.quadSize = startSize;
        this.roll = spin != 0 ? this.random.nextFloat() * 6.2831855f : 0f;
        this.oRoll = this.roll;
        if (randomSprite) setSprite(sprites.get(this.random));
    }

    @Override
    public void tick() {
        super.tick();
        float t = Math.min(1f, (float) age / (float) lifetime);
        this.quadSize = startSize + (endSize - startSize) * t;
        this.alpha = 1f - t * t;
        this.oRoll = this.roll;
        this.roll += spin;
        if (animate) setSpriteFromAge(sprites);
    }

    @Override public int getLightCoords(float partialTick) { return 0xF000F0; } // always full-bright
    @Override public SingleQuadParticle.Layer getLayer() { return layer; }

    public record Provider(SpriteSet sprites, int life, float start, float end, boolean animate, float spin, float rise, boolean randomSprite)
            implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz, RandomSource random) {
            return new FxParticle(level, x, y, z, vx, vy, vz, sprites, life, start, end, animate, spin, rise, randomSprite);
        }
    }

    public static void registerAll() {
        ParticleProviderRegistry r = ParticleProviderRegistry.getInstance();
        //                                          life start end  anim   spin  rise  random
        r.register(ModParticles.HIT,       s -> new Provider(s,  8, 0.8f, 1.5f, true,  0f,    0f,    false)); // impact star
        r.register(ModParticles.TRAIL,     s -> new Provider(s, 12, 0.7f, 0.05f, false, 0f,   0f,    false)); // boost / light speed trail
        r.register(ModParticles.SHOCKWAVE, s -> new Provider(s, 10, 0.4f, 4.5f, false, 0f,   0f,    false)); // expanding ring
        r.register(ModParticles.SUMMON,    s -> new Provider(s, 22, 0.5f, 0.15f, false, 0.2f, 0f,    false)); // sparkles
        r.register(ModParticles.FIST,      s -> new Provider(s, 14, 0.6f, 1.0f, false, 0.12f, 0f,    false)); // fists
        r.register(ModParticles.ORA,       s -> new Provider(s, 16, 1.1f, 1.6f, false, 0f,    0.02f, true));  // ORA text
        r.register(ModParticles.MENACE,    s -> new Provider(s, 30, 0.8f, 1.2f, false, 0f,    0.03f, false)); // menacing marks
        r.register(ModParticles.FLAME,     s -> new Provider(s, 16, 0.9f, 0.2f, false, 0f,    0.04f, false)); // orange aura
        r.register(ModParticles.DCFLAME,   s -> new Provider(s, 18, 1.0f, 0.25f, false, 0f,   0.05f, false)); // purple aura
    }
}
