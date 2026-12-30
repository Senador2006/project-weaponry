package com.betterpvp.client.particle;

import com.betterpvp.BetterPvP;
import com.betterpvp.particle.PlaneParticleOptions;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * A sprite lying on a plane of the world ({@link PlaneParticleOptions}), seen from both sides and
 * glowing. It can wait a few ticks before showing up, so a shape sent in one packet still unrolls.
 */
class PlaneParticle extends SingleQuadParticle {
    /** Its own group: vanilla's skips a particle whose centre is off screen, and these are blocks wide. */
    static final ParticleRenderType GROUP = new ParticleRenderType(BetterPvP.MODID + ":planes", "PW");

    private final SpriteSet sprites;
    private final Quaternionf front;
    private final Quaternionf back;
    private final boolean mirrored;
    private int delay;
    /** Blocks it drifts per tick. */
    private double vx;
    private double vy;
    private double vz;

    PlaneParticle(ClientLevel level, double x, double y, double z, PlaneParticleOptions options, SpriteSet sprites, int lifetime, int delay) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.lifetime = lifetime;
        this.delay = delay;
        this.quadSize = Math.abs(options.size());
        this.mirrored = options.size() < 0.0F;
        this.setColor(ARGB.red(options.color()) / 255.0F, ARGB.green(options.color()) / 255.0F, ARGB.blue(options.color()) / 255.0F);
        float yaw = options.yaw() * Mth.DEG_TO_RAD;
        float pitch = options.pitch() * Mth.DEG_TO_RAD;
        Vector3f ahead = new Vector3f(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
        Vector3f right = new Vector3f(-Mth.cos(yaw), 0.0F, -Mth.sin(yaw)).rotateAxis(options.roll() * Mth.DEG_TO_RAD, ahead.x, ahead.y, ahead.z);
        this.front = new Matrix3f(right, ahead, new Vector3f(right).cross(ahead)).getNormalizedRotation(new Quaternionf());
        this.back = new Quaternionf(this.front).rotateY(Mth.PI);
        this.setSpriteFromAge(sprites);
    }

    PlaneParticle drifting(double vx, double vy, double vz) {
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
        return this;
    }

    @Override
    public void tick() {
        if (this.delay > 0) {
            this.delay--;
            return;
        }
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        this.setPos(this.x + this.vx, this.y + this.vy, this.z + this.vz);
        this.animate();
    }

    /** The next picture. */
    protected void animate() {
        this.setSpriteFromAge(this.sprites);
    }

    /** How visible it is, {@code t} from 0 (born) to 1 (gone). */
    protected float fade(float t) {
        return 1.0F;
    }

    /** How big it is, as a share of its size. */
    protected float grow(float t) {
        return 1.0F;
    }

    /** Turns the picture on its plane, in radians. */
    protected float turn(float partialTick) {
        return 0.0F;
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        if (this.delay > 0) {
            return;
        }
        float t = Mth.clamp((this.age + partialTick) / this.lifetime, 0.0F, 1.0F);
        float alpha = this.fade(t);
        if (alpha < 0.02F) {
            return;
        }
        float x = (float) (Mth.lerp(partialTick, this.xo, this.x) - camera.position().x);
        float y = (float) (Mth.lerp(partialTick, this.yo, this.y) - camera.position().y);
        float z = (float) (Mth.lerp(partialTick, this.zo, this.z) - camera.position().z);
        float size = this.quadSize * this.grow(t);
        int color = ARGB.colorFromFloat(alpha, this.rCol, this.gCol, this.bCol);
        float turn = this.turn(partialTick);
        float left = this.mirrored ? this.getU1() : this.getU0();
        float right = this.mirrored ? this.getU0() : this.getU1();
        Quaternionf q = new Quaternionf(this.front).rotateZ(turn);
        state.add(this.getLayer(), x, y, z, q.x, q.y, q.z, q.w, size, left, right, this.getV0(), this.getV1(), color, LightCoordsUtil.FULL_BRIGHT);
        // From behind it is the same picture in the same place: turned over, so its left and right swap.
        q.set(this.back).rotateZ(-turn);
        state.add(this.getLayer(), x, y, z, q.x, q.y, q.z, q.w, size, right, left, this.getV0(), this.getV1(), color, LightCoordsUtil.FULL_BRIGHT);
    }

    @Override
    public ParticleRenderType getGroup() {
        return GROUP;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    protected AABB bounds() {
        return new AABB(this.x, this.y, this.z, this.x, this.y, this.z).inflate(this.quadSize * 1.42);
    }

    static final class Group extends ParticleGroup<PlaneParticle> {
        private final QuadParticleRenderState state = new QuadParticleRenderState();

        Group(ParticleEngine engine) {
            super(engine);
        }

        @Override
        public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTick) {
            for (PlaneParticle particle : this.particles) {
                if (frustum.isVisible(particle.bounds())) {
                    particle.extract(this.state, camera, partialTick);
                }
            }
            return this.state;
        }
    }
}
