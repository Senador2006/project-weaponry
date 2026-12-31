package com.betterpvp.client.particle;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.betterpvp.particle.PlaneParticleOptions;
import com.betterpvp.registry.ModParticles;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The trim abilities' particles (v1.4.0); what the velocity means to each one is in {@link ModParticles}. */
final class TrimParticles {
    static void register(RegisterParticleProvidersEvent event) {
        // ---- on a plane of the world
        event.registerSpriteSet(ModParticles.TRIM_CIRCLE.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, options, sprites, 26, 0) {
                    @Override
                    protected float fade(float t) {
                        return Math.min(1.0F, 2.6F * (1.0F - t));
                    }

                    @Override
                    protected float grow(float t) {
                        float open = Math.min(1.0F, t * 5.0F);
                        return open * (2.0F - open);
                    }

                    @Override
                    protected float turn(float partialTick) {
                        float t = (this.age + partialTick) / this.lifetime;
                        return 2.4F * t * (2.0F - t); // spins up fast and settles
                    }
                });
        event.registerSpriteSet(ModParticles.TRIM_TARGET.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Lasting(level, x, y, z, options, sprites, 0.03F));
        event.registerSpriteSet(ModParticles.TRIM_CLOCK.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Lasting(level, x, y, z, options, sprites, -0.012F));
        event.registerSpriteSet(ModParticles.TRIM_DASH.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Lasting(level, x, y, z, new PlaneParticleOptions(options.type(), (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG), 0.0F, 0.0F,
                        options.size(), options.color()), sprites, 0.0F));
        event.registerSpriteSet(ModParticles.TRIM_WIND.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Wind(level, x, y, z, options, sprites, (int) dx, (float) dy));
        event.registerSpriteSet(ModParticles.TRIM_HEX.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, PlaneParticleOptions.across(options.type(), new Vec3(dx, dy, dz), options.size()).tinted(options.color()),
                        sprites, Math.max(1, Math.round(options.roll())), 0) {
                    @Override
                    protected float fade(float t) {
                        return Math.min(1.0F, 1.8F * (1.0F - t)) * 0.9F;
                    }

                    @Override
                    protected float grow(float t) {
                        return Math.min(1.0F, 0.6F + t * 3.0F);
                    }
                });
        event.registerSpriteSet(ModParticles.TRIM_WAVE.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, options, sprites, 5, 0) {
                    @Override
                    protected float fade(float t) {
                        return 0.92F * (1.0F - t * t * t);
                    }
                }.drifting(dx, dy, dz));
        event.registerSpriteSet(ModParticles.TRIM_RAY.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Ray(level, x, y, z, options, sprites, new Vec3(dx, dy, dz)));

        // ---- facing the camera
        event.registerSpriteSet(ModParticles.TRIM_MOTE.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                tinted(new LegendaryParticles.Twinkle(level, x, y, z, dx, dy, dz, options.size(), 13, sprites), options.color()));
        event.registerSpriteSet(ModParticles.TRIM_FLAME.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Fire(level, x, y, z, dx, dy, dz, options, sprites));
        event.registerSpriteSet(ModParticles.TRIM_SYMBOL.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Symbol(level, x, y, z, options, sprites, (int) dx));
        event.registerSpriteSet(ModParticles.TRIM_LEAF.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Flutter(level, x, y, z, dx, dy, dz, sprites, 0.085F, 0.035F, 30));
        event.registerSpriteSet(ModParticles.TRIM_SNOW.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Flutter(level, x, y, z, dx, dy, dz, sprites, 0.075F, 0.05F, 26));
        event.registerSpriteSet(ModParticles.TRIM_CONFETTI.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) -> {
            Flutter confetti = new Flutter(level, x, y, z, dx, dy, dz, sprites, 0.07F, 0.12F, 34);
            return tinted(confetti, Mth.hsvToRgb(random.nextFloat(), 0.72F, 1.0F));
        });
        event.registerSpriteSet(ModParticles.TRIM_WATER.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new ModParticleProviders.BloodDrop(level, x, y, z, dx, dy, dz, sprites));
        event.registerSpriteSet(ModParticles.TRIM_HEART.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Heart(level, x, y, z, dx, dy, dz, sprites));
    }

    private static LegendaryParticles.Glowing tinted(LegendaryParticles.Glowing particle, int color) {
        particle.setColor(ARGB.red(color) / 255.0F, ARGB.green(color) / 255.0F, ARGB.blue(color) / 255.0F);
        return particle;
    }

    /** Fades in and out over 16 ticks: sent again every 8, it looks still (and turns with the world's clock). */
    private static final class Lasting extends PlaneParticle {
        private final float speed;

        Lasting(ClientLevel level, double x, double y, double z, PlaneParticleOptions options, SpriteSet sprites, float speed) {
            super(level, x, y, z, options, sprites, 16, 0);
            this.speed = speed;
        }

        @Override
        protected float fade(float t) {
            return 0.95F * Mth.sin(t * Mth.PI);
        }

        @Override
        protected float turn(float partialTick) {
            return (this.level.getGameTime() % 72000 + partialTick) * this.speed;
        }
    }

    /** Gusts turning around their middle. */
    private static final class Wind extends PlaneParticle {
        private final float spin;
        private final float from;

        Wind(ClientLevel level, double x, double y, double z, PlaneParticleOptions options, SpriteSet sprites, int delay, float spin) {
            super(level, x, y, z, options, sprites, 12, delay);
            this.spin = spin;
            this.from = this.random.nextFloat() * Mth.TWO_PI;
            this.setSprite(sprites.get(this.random));
        }

        @Override
        protected void animate() {
            // the same gusts from beginning to end
        }

        @Override
        protected float fade(float t) {
            return 0.85F * Mth.sin(t * Mth.PI);
        }

        @Override
        protected float grow(float t) {
            return 0.9F + 0.15F * t;
        }

        @Override
        protected float turn(float partialTick) {
            return this.from + (this.age + partialTick) * this.spin;
        }
    }

    /** A beam: slices of the same picture in a row, each turned to the camera around the beam. */
    private static final class Ray extends PlaneParticle {
        /** The glow takes about this share of its picture. */
        private static final float SLICE = 1.6F;
        private static final int MOST_SLICES = 96;
        private final Vec3 way;
        private final TextureAtlasSprite glow;
        private final TextureAtlasSprite core;
        private final float slice;
        private final int slices;

        Ray(ClientLevel level, double x, double y, double z, PlaneParticleOptions options, SpriteSet sprites, Vec3 way) {
            super(level, x, y, z, options, sprites, Math.max(1, Math.round(options.roll())), 0);
            this.way = way;
            this.glow = sprites.get(0, 1);
            this.core = sprites.get(1, 1);
            float length = (float) way.length();
            this.slices = Mth.clamp(Math.round(length / (2.0F * options.size() * SLICE)), 1, MOST_SLICES);
            this.slice = length / this.slices / 2.0F;
        }

        @Override
        protected AABB bounds() {
            return new AABB(this.x, this.y, this.z, this.x + this.way.x, this.y + this.way.y, this.z + this.way.z).inflate(this.slice);
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
            float t = Mth.clamp((this.age + partialTick) / this.lifetime, 0.0F, 1.0F);
            float alpha = 1.0F - t * t;
            if (alpha < 0.02F) {
                return;
            }
            Vec3 from = new Vec3(this.x, this.y, this.z).subtract(camera.position());
            Vector3f axis = this.way.normalize().toVector3f();
            int glowColor = ARGB.colorFromFloat(alpha, this.rCol, this.gCol, this.bCol);
            int coreColor = ARGB.colorFromFloat(alpha, 0.35F + 0.65F * this.rCol, 0.35F + 0.65F * this.gCol, 0.35F + 0.65F * this.bCol);
            for (int i = 0; i < this.slices; i++) {
                Vec3 at = from.add(this.way.scale((i + 0.5) / this.slices));
                Vector3f side = at.toVector3f().cross(axis);
                if (side.lengthSquared() < 1.0E-6F || at.lengthSqr() < 0.25) {
                    continue; // right at the eyes
                }
                side.normalize();
                Quaternionf q = new Matrix3f(side, axis, new Vector3f(side).cross(axis)).getNormalizedRotation(new Quaternionf());
                slice(state, at, q, this.glow, glowColor);
                slice(state, at, q, this.core, coreColor);
            }
        }

        private void slice(QuadParticleRenderState state, Vec3 at, Quaternionf q, TextureAtlasSprite sprite, int color) {
            state.add(this.getLayer(), (float) at.x, (float) at.y, (float) at.z, q.x, q.y, q.z, q.w, this.slice, sprite.getU0(), sprite.getU1(),
                    sprite.getV0(), sprite.getV1(), color, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    /** Fire of any colour: white-hot at first, then its own. */
    private static final class Fire extends LegendaryParticles.Flame {
        private final int color;

        Fire(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, PlaneParticleOptions options, SpriteSet sprites) {
            super(level, x, y, z, dx, dy, dz, options.size(), 11, sprites);
            this.color = options.color();
            cool();
        }

        private void cool() {
            float t = Math.min(1.0F, this.age * 1.8F / this.lifetime);
            this.setColor(warm(ARGB.red(this.color), t), warm(ARGB.green(this.color), t), warm(ARGB.blue(this.color), t));
        }

        private static float warm(int channel, float t) {
            return Mth.lerp(t, 0.45F + 0.55F * channel / 255.0F, channel / 255.0F);
        }

        @Override
        public void tick() {
            super.tick();
            cool();
        }
    }

    /** A symbol over someone's head: pops up, hangs there and goes. */
    private static final class Symbol extends LegendaryParticles.Glowing {
        Symbol(ClientLevel level, double x, double y, double z, PlaneParticleOptions options, SpriteSet sprites, int index) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites);
            this.lifetime = 30;
            this.quadSize = LegendaryParticles.seenFrom(x, y, z, options.size(), 0.3);
            this.setSprite(sprites.get(index, com.betterpvp.trim.TrimSymbol.values().length - 1));
            tinted(this, options.color());
        }

        @Override
        float share() {
            return 0.3F;
        }

        @Override
        public void tick() {
            super.tick();
            this.yd = 0.012;
            float left = (float) (this.lifetime - this.age) / this.lifetime;
            this.setAlpha(Math.min(1.0F, left * 3.0F));
        }

        @Override
        public float getQuadSize(float partialTick) {
            float t = Math.min(1.0F, (this.age + partialTick) / 6.0F);
            float back = t - 1.0F;
            return this.quadSize * (1.0F + 2.7F * back * back * back + 1.7F * back * back); // a little too far, and back
        }
    }

    /** Something light that turns as it falls: a leaf, a snowflake, confetti. */
    private static final class Flutter extends LegendaryParticles.Glowing {
        private final float spin;
        private final float phase;

        Flutter(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, float size, float gravity, int life) {
            super(level, x, y, z, dx, dy, dz, sprites);
            this.gravity = gravity;
            this.friction = 0.92F;
            this.lifetime = life + this.random.nextInt(life / 2);
            this.quadSize = size * (0.75F + this.random.nextFloat() * 0.5F);
            this.spin = (this.random.nextFloat() - 0.5F) * 0.35F;
            this.phase = this.random.nextFloat() * Mth.TWO_PI;
            this.roll = this.phase;
            this.oRoll = this.roll;
            this.setSprite(sprites.get(this.random));
        }

        @Override
        public void tick() {
            super.tick();
            this.oRoll = this.roll;
            this.roll += this.spin;
            this.xd += Math.cos(this.phase + this.age * 0.25F) * 0.004;
            this.zd += Math.sin(this.phase + this.age * 0.25F) * 0.004;
        }

        @Override
        public float getQuadSize(float partialTick) {
            return this.quadSize * Mth.clamp((this.lifetime - this.age - partialTick) / 6.0F, 0.0F, 1.0F);
        }
    }

    /** A heart that beats as it rises. */
    private static final class Heart extends LegendaryParticles.Glowing {
        Heart(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z, dx, dy, dz, sprites);
            this.friction = 0.93F;
            this.gravity = -0.03F;
            this.lifetime = 18 + this.random.nextInt(10);
            this.quadSize = 0.12F + this.random.nextFloat() * 0.05F;
        }

        @Override
        public float getQuadSize(float partialTick) {
            float now = this.age + partialTick;
            return this.quadSize * Mth.clamp((this.lifetime - now) / 5.0F, 0.0F, 1.0F) * (1.0F + 0.16F * Math.max(0.0F, Mth.sin(now * 0.9F)));
        }
    }

    private TrimParticles() {}
}
