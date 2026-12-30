package com.betterpvp.client.particle;

import com.betterpvp.config.ClientConfig;
import com.betterpvp.particle.PlaneParticleOptions;
import com.betterpvp.registry.ModParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import org.joml.Quaternionf;

/** The legendaries' particles (v1.4.0); what the velocity means to each one is in {@link ModParticles}. */
final class LegendaryParticles {
    static void register(RegisterParticleProvidersEvent event) {
        // ---- on a plane of the world
        event.registerSpriteSet(ModParticles.ABYSS_SWEEP.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, options, sprites, 7, (int) dx));
        event.registerSpriteSet(ModParticles.REAPER_SLASH.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, options, sprites, 4, 0) {
                    @Override
                    protected float fade(float t) {
                        return 1.0F - t * t;
                    }

                    @Override
                    protected float grow(float t) {
                        return 1.0F - 0.3F * t;
                    }
                }.drifting(dx, dy, dz));
        event.registerSpriteSet(ModParticles.SONIC_RING.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, scaled(options, dy), sprites, 7, (int) dx) {
                    @Override
                    protected float fade(float t) {
                        return Math.min(1.0F, 1.7F * (1.0F - t));
                    }

                    @Override
                    protected float grow(float t) {
                        return 0.7F + 0.3F * t;
                    }
                });
        event.registerSpriteSet(ModParticles.SHOCK_RING.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, options, sprites, 9, (int) dx));
        event.registerSpriteSet(ModParticles.QUAKE_CRACK.get(), sprites -> {
            return (options, level, x, y, z, dx, dy, dz, random) -> new PlaneParticle(level, x, y, z, options, sprites, 44, 0) {
                @Override
                protected float fade(float t) {
                    return Math.min(1.0F, 3.0F * (1.0F - t));
                }

                @Override
                protected float grow(float t) {
                    return Math.min(1.0F, 0.35F + t * 9.0F); // splits open in a few ticks
                }
            };
        });
        event.registerSpriteSet(ModParticles.ATOMIC_CIRCLE.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new PlaneParticle(level, x, y, z, options, sprites, 16, 0) {
                    @Override
                    protected float fade(float t) {
                        return 0.9F * Mth.sin(t * Mth.PI); // the next one comes in as this one goes out
                    }

                    @Override
                    protected float turn(float partialTick) {
                        return (this.level.getGameTime() % 3600 + partialTick) * 0.035F; // from the world's clock: they all line up
                    }
                });

        // ---- facing the camera
        event.registerSpriteSet(ModParticles.ATOMIC_CUT.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Cut(level, x, y, z, (float) dx, (int) dy, sprites));
        event.registerSpriteSet(ModParticles.ABYSS_MOTE.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Flame(level, x, y, z, dx, dy, dz, 0.07F, 12, sprites));
        event.registerSpriteSet(ModParticles.DRAGON_FLAME.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Flame(level, x, y, z, dx, dy, dz, 0.17F, 12, sprites));
        event.registerSpriteSet(ModParticles.THUNDER_ARC.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Arc(level, x, y, z, dx, dy, dz, sprites));
        event.registerSpriteSet(ModParticles.ATOMIC_SPARK.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Twinkle(level, x, y, z, dx, dy, dz, 0.07F, 9, sprites));
        event.registerSpriteSet(ModParticles.CROWN_GLINT.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Twinkle(level, x, y, z, dx, dy, dz, 0.075F, 14, sprites));
        event.registerSpriteSet(ModParticles.SOUL_STREAM.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                new Stream(level, x, y, z, dx, dy, dz, 0.15F, true, sprites));
        event.registerSpriteSet(ModParticles.BLOOD_STREAM.get(), sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                ClientConfig.showBlood() ? new Stream(level, x, y, z, dx, dy, dz, 0.075F, false, sprites) : null);
    }

    private static PlaneParticleOptions scaled(PlaneParticleOptions o, double share) {
        return new PlaneParticleOptions(o.type(), o.yaw(), o.pitch(), o.roll(), (float) (o.size() * share), o.color());
    }

    /** Up close a picture facing the camera would cover the whole screen: never more than this share of its distance. */
    static float seenFrom(double x, double y, double z, double size, double share) {
        double away = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(new Vec3(x, y, z));
        return (float) Math.min(size, away * share);
    }

    /** What they have in common: animated by age, glowing, through blocks. */
    abstract static class Glowing extends SingleQuadParticle {
        final SpriteSet sprites;

        Glowing(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z, sprites.first());
            this.sprites = sprites;
            this.xd = dx;
            this.yd = dy;
            this.zd = dz;
            this.hasPhysics = false;
        }

        @Override
        public int getLightCoords(float partialTick) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        /** The most of its distance to the camera it takes up: a spark by the player's own eyes stays a spark. */
        float share() {
            return 0.1F;
        }

        @Override
        protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partialTick) {
            float size = this.quadSize;
            float seen = this.getQuadSize(partialTick);
            if (seen > 0.0F) {
                this.quadSize *= Math.min(1.0F, Mth.sqrt(x * x + y * y + z * z) * this.share() / seen);
            }
            super.extractRotatedQuad(state, rotation, x, y, z, partialTick);
            this.quadSize = size;
        }

        final int worldLight(float partialTick) {
            return super.getLightCoords(partialTick);
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }
    }

    /** Fire: rises, sways and burns out. */
    static class Flame extends Glowing {
        private final float sway;

        Flame(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, float size, int life, SpriteSet sprites) {
            super(level, x, y, z, dx, dy + 0.015, dz, sprites);
            this.gravity = -0.07F;
            this.friction = 0.88F;
            this.lifetime = life + this.random.nextInt(life);
            this.quadSize = size * (0.7F + this.random.nextFloat() * 0.6F);
            this.sway = this.random.nextFloat() * Mth.TWO_PI;
            this.setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            this.xd += Math.cos(this.sway + this.age * 0.6F) * 0.003;
            this.zd += Math.sin(this.sway + this.age * 0.6F) * 0.003;
            this.setSpriteFromAge(this.sprites);
        }
    }

    /** A bolt that jumps to another shape every other tick. */
    private static final class Arc extends Glowing {
        Arc(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z, dx, dy, dz, sprites);
            this.friction = 0.8F;
            this.lifetime = 5 + this.random.nextInt(5);
            this.quadSize = seenFrom(x, y, z, 0.24F + this.random.nextFloat() * 0.2F, 0.13);
            jump();
        }

        private void jump() {
            this.setSprite(this.sprites.get(this.random));
            this.roll = this.random.nextFloat() * Mth.TWO_PI;
            this.oRoll = this.roll;
        }

        @Override
        float share() {
            return 0.13F;
        }

        @Override
        public void tick() {
            super.tick();
            if (this.age % 2 == 0) {
                jump();
            }
            this.setAlpha(this.age % 4 == 3 ? 0.45F : 1.0F);
        }
    }

    /** A star that opens and closes. */
    static final class Twinkle extends Glowing {
        Twinkle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, float size, int life, SpriteSet sprites) {
            super(level, x, y, z, dx, dy, dz, sprites);
            this.friction = 0.86F;
            this.lifetime = life + this.random.nextInt(life / 2 + 1);
            this.quadSize = size * (0.75F + this.random.nextFloat() * 0.5F);
            this.setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            this.setSpriteFromAge(this.sprites);
        }
    }

    /** The line of a cut: stays where it was made. */
    private static final class Cut extends Glowing {
        private int delay;

        Cut(ClientLevel level, double x, double y, double z, float angle, int delay, SpriteSet sprites) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites);
            this.delay = delay;
            this.lifetime = 6;
            this.quadSize = seenFrom(x, y, z, 1.45, 0.5);
            this.roll = angle;
            this.oRoll = angle;
            // In front of the body it cuts, from wherever it is seen.
            Vec3 toCamera = Minecraft.getInstance().gameRenderer.mainCamera().position().subtract(x, y, z);
            Vec3 at = new Vec3(x, y, z).add(toCamera.normalize().scale(Math.min(0.65, toCamera.length() * 0.4)));
            this.setPos(at.x, at.y, at.z);
            this.xo = at.x;
            this.yo = at.y;
            this.zo = at.z;
            this.setSpriteFromAge(sprites);
        }

        @Override
        float share() {
            return 0.5F;
        }

        @Override
        public void tick() {
            if (this.delay > 0) {
                this.delay--;
            } else if (this.age++ >= this.lifetime) {
                this.remove();
            } else {
                this.setSpriteFromAge(this.sprites);
            }
        }

        @Override
        public float getQuadSize(float partialTick) {
            return this.delay > 0 ? 0.0F : this.quadSize;
        }
    }

    /** Flows along a curve to where its vector points, and is gone when it gets there. */
    private static final class Stream extends Glowing {
        private final Vec3 from;
        private final Vec3 way;
        private final Vec3 bend;
        private final boolean burning;

        Stream(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, float size, boolean burning, SpriteSet sprites) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites);
            this.from = new Vec3(x, y, z);
            this.way = new Vec3(dx, dy, dz);
            this.burning = burning;
            double length = this.way.length();
            this.bend = new Vec3(this.random.nextGaussian(), 0.6 + this.random.nextGaussian() * 0.6, this.random.nextGaussian())
                    .scale(0.18 * Math.min(4.0, length) + 0.1);
            this.lifetime = 10 + (int) (length * 0.8) + this.random.nextInt(9);
            this.quadSize = size * (0.7F + this.random.nextFloat() * 0.6F);
            if (burning) {
                this.setSpriteFromAge(sprites);
            } else {
                this.setSprite(sprites.get(this.random));
            }
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            double t = (double) this.age / this.lifetime;
            double eased = t * t * (3.0 - 2.0 * t);
            Vec3 at = this.from.add(this.way.scale(eased)).add(this.bend.scale(4.0 * t * (1.0 - t)));
            this.setPos(at.x, at.y, at.z);
            if (this.burning) {
                this.setSprite(this.sprites.get(this.age / 2 % 4, 8)); // its living frames
            }
        }

        @Override
        public float getQuadSize(float partialTick) {
            float left = (this.lifetime - this.age - partialTick) / 4.0F;
            return this.quadSize * Mth.clamp(left, 0.25F, 1.0F);
        }

        @Override
        public int getLightCoords(float partialTick) {
            return this.burning ? LightCoordsUtil.FULL_BRIGHT : this.worldLight(partialTick);
        }
    }

    private LegendaryParticles() {}
}
