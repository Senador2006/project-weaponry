package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * CartPvP finisher (bow with the CartPvP perk): a TNT minecart comes rushing in from behind the
 * player, launches into the air toward the enemy, and the player blows it up right above the
 * enemy's head with a flaming arrow. Both actors stay where they are.
 *
 * Two ways in: shooting a TNT minecart that has the enemy within 5 blocks (that cart is used:
 * scene 1 shows it lit and shaking before it jumps), or shooting the enemy itself (a cart rushes
 * in from behind the player).
 *
 * <pre>
 * Scene 1  0-12  shot cart: close on the cart, fuse lit, shaking; otherwise ground level next to
 *                the player with the cart rushing in. Launch at 12
 * Scene 2 12-30  tracking the flying, tumbling cart (slow motion at the top), fuse lit
 * Scene 3 30-36  over the shoulder: the player draws and shoots a flaming arrow (34)
 * Scene 4 36-44  low next to the enemy looking up: the cart overhead, the arrow comes in
 * Scene 5 44-68  boom (white flash, kill at 44, the body flies), wide shot of the explosion
 * </pre>
 */
public final class CartFinisherTimeline implements FinisherTimeline {
    public static final int LAUNCH = 12;
    public static final int PRIMED = 14;
    /** When the fuse is lit if the cart was shot (right away). */
    public static final int PRIMED_SHOT = 2;
    public static final int DRAW = 30;
    public static final int SHOOT = 34;
    public static final int LOOK_UP = 36;
    public static final int IMPACT = 44;
    public static final int KILL = 44;
    public static final int END = 68;

    /** The cart rolls on this side of the player (so it doesn't run through them). */
    private static final double LANE = 1.3;
    /** How high above the enemy's feet the cart is when it blows up. */
    private static final double BLAST_HEIGHT = 3.2;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;
    private final double distance;
    private final Vec3 cartStart;
    private final Vec3 launchPoint;
    private final Vec3 blastPoint;
    private final Vec3 arrowStart;
    /** The TNT minecart the player shot, or null when it rushes in from behind the player. */
    private final Vec3 shotCart;
    private final double arcHeight;

    public CartFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos, Vec3 shotCart) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
        this.distance = Math.max(1.0, targetPos.subtract(anchor).horizontalDistance());
        this.shotCart = shotCart;
        if (shotCart != null) {
            this.cartStart = shotCart;
            this.launchPoint = shotCart;
        } else {
            this.cartStart = anchor.add(forward.scale(-9.0)).add(right.scale(LANE));
            this.launchPoint = anchor.add(forward.scale(1.0)).add(right.scale(LANE));
        }
        this.blastPoint = targetPos.add(0.0, BLAST_HEIGHT, 0.0);
        this.arrowStart = anchor.add(0.0, 1.5, 0.0).add(forward.scale(0.5));
        double flight = blastPoint.subtract(launchPoint).horizontalDistance();
        this.arcHeight = 2.5 + flight * 0.12;
    }

    /** Whether the finisher started by shooting a real TNT minecart. */
    public boolean fromShotCart() {
        return shotCart != null;
    }

    public int primedTick() {
        return shotCart != null ? PRIMED_SHOT : PRIMED;
    }

    @Override
    public int kill() {
        return KILL;
    }

    @Override
    public int end() {
        return END;
    }

    @Override
    public boolean isBlack(float t) {
        return false;
    }

    @Override
    public int fadeOutTicks() {
        return 0;
    }

    @Override
    public int flash(float t) {
        if (t >= IMPACT && t < IMPACT + 1) {
            return FLASH_WHITE;
        }
        return t >= IMPACT + 1 && t < IMPACT + 3 ? FLASH_INVERT : FLASH_NONE;
    }

    /** Speed lines on the launch, a fiery burst and an orange afterglow on the blast. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        float launch = FinisherTimeline.fxProgress(t, LAUNCH, 8);
        if (launch >= 0.0F) {
            fx.add(ScreenFx.speedLines(1.0F - launch, 0xFFF0D0));
        }
        float burst = FinisherTimeline.fxProgress(t, IMPACT, 9);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xFF9A3A));
        }
        return fx;
    }

    @Override
    public int tint(float t) {
        if (t >= IMPACT + 3 && t < IMPACT + 14) {
            return Math.round(90 * (1.0F - (t - IMPACT - 3) / 11.0F)) << 24 | 0xFF7A20;
        }
        return 0;
    }

    /** The explosion throws the body away from the player and up. */
    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.9).add(0.0, 1.1, 0.0);
    }

    public Vec3 blastPoint() {
        return blastPoint;
    }

    // ------------------------------------------------------------------ props

    public Vec3 cartAt(float t) {
        if (t < LAUNCH) {
            if (shotCart != null) {
                // Lit and shaking harder and harder before it jumps.
                float k = Math.max(0.0F, t) / LAUNCH * 0.06F;
                return shotCart.add(Mth.sin(t * 2.7F) * k, Math.max(0.0F, Mth.sin(t * 3.3F)) * k, Mth.cos(t * 3.1F) * k);
            }
            return cartStart.add(launchPoint.subtract(cartStart).scale(Math.max(0.0F, t) / LAUNCH));
        }
        double u = Mth.clamp((t - LAUNCH) / (IMPACT - LAUNCH), 0.0, 1.0);
        double s = u + 0.5 * Math.sin(2.0 * Math.PI * u) / (2.0 * Math.PI); // slow at the top
        double arc = arcHeight * 4.0 * s * (1.0 - s);
        return launchPoint.add(blastPoint.subtract(launchPoint).scale(s)).add(0.0, arc, 0.0);
    }

    private Vec3 arrowAt(float t) {
        double s = Mth.clamp((t - SHOOT) / (IMPACT - SHOOT), 0.0, 1.0);
        return arrowStart.add(blastPoint.subtract(arrowStart).scale(s));
    }

    @Override
    public List<Prop> props(float t) {
        if (t >= IMPACT) {
            return List.of(); // blown up
        }
        // In the air: spinning and rocking (minecart pitch is limited to ±90°, so no full flips).
        float air = Math.max(0.0F, t - LAUNCH);
        float cartYaw = forwardYaw + 90.0F + air * 14.0F;
        float cartPitch = 35.0F * Mth.sin(air * 0.4F);
        Prop cart = new Prop(0, PropKind.TNT_MINECART, cartAt(t), cartYaw, cartPitch, false);
        if (t < SHOOT) {
            return List.of(cart);
        }
        Vec3 dir = blastPoint.subtract(arrowStart).normalize();
        Prop arrow = new Prop(1, PropKind.ARROW, arrowAt(t), FinisherTimeline.arrowYaw(dir), FinisherTimeline.arrowPitch(dir), true);
        return List.of(cart, arrow);
    }

    // ------------------------------------------------------------------ actors

    @Override
    public Pose attacker(float t) {
        if (t < DRAW) {
            return new Pose(anchor, forwardYaw, forwardYaw, 0.0F);
        }
        Vec3 eye = anchor.add(0.0, 1.62, 0.0);
        float yaw = FinisherTimeline.yawOf(blastPoint.subtract(eye));
        return new Pose(anchor, yaw, yaw, FinisherTimeline.pitchTo(eye, blastPoint));
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        float pitch = t >= LOOK_UP ? -50.0F : 0.0F;
        return new Pose(targetPos, yaw, yaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {

        if (t < LAUNCH && shotCart != null) {
            // 1: close on the shot cart (from the player's side), fuse lit, rattling, about to jump.
            Vec3 toPlayer = anchor.subtract(shotCart);
            Vec3 flat = new Vec3(toPlayer.x, 0.0, toPlayer.z);
            flat = flat.lengthSqr() < 1.0E-4 ? forward.scale(-1.0) : flat.normalize();
            Vec3 side = new Vec3(-flat.z, 0.0, flat.x);
            float s = Cinema.ease(Cinema.progress(t, 0, LAUNCH));
            Vec3 pos = shotCart.add(flat.scale(2.6 - 0.8 * s)).add(side.scale(1.0)).add(0.0, 0.7, 0.0);
            CameraShot shot = Cinema.frame(pos, shotCart.add(0.0, 0.5, 0.0), 58.0F, 1, -0.1F, 0.0F);
            return Cinema.handheld(shot, t, 0.4F + 0.8F * s);
        }
        if (t < LAUNCH) {
            // 1: at ground level next to the player, the cart rushing at the camera.
            Vec3 pos = anchor.add(forward.scale(2.0)).add(right.scale(2.6)).add(0.0, 0.3, 0.0);
            return Cinema.handheld(FinisherTimeline.look(pos, cartAt(t).add(0.0, 0.4, 0.0), 74.0F, 1), t, 0.6F);
        }
        if (t < DRAW) {
            // 2: tracking the flying cart from the side, the zoom closing at the top, horizon tilted.
            float s = Cinema.ease(Cinema.progress(t, LAUNCH, DRAW));
            Vec3 cart = cartAt(t);
            Vec3 pos = cart.add(right.scale(5.0)).subtract(forward.scale(1.0)).add(0.0, 0.5, 0.0);
            CameraShot shot = Cinema.frame(pos, cart.add(0.0, 0.4, 0.0), Mth.lerp(s, 62.0F, 48.0F), 2, 0.0F, 0.0F);
            return Cinema.handheld(Cinema.dutch(Cinema.shake(shot, t, LAUNCH, 2.0F, 5.0F), 6.0F), t, 0.5F);
        }
        if (t < LOOK_UP) {
            // 3: over the shoulder, looking up at the cart while the player shoots.
            Vec3 pos = anchor.subtract(forward.scale(1.2)).add(right.scale(-0.6)).add(0.0, 1.8, 0.0);
            CameraShot shot = Cinema.frame(pos, cartAt(t), 60.0F, 3, 0.15F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, SHOOT, 1.5F, 4.0F), t, 0.3F);
        }
        if (t < IMPACT) {
            // 4: low next to the enemy, looking up at the cart above it, tilted.
            Vec3 pos = targetPos.add(right.scale(1.2)).subtract(forward.scale(0.8)).add(0.0, 0.35, 0.0);
            CameraShot shot = Cinema.frame(pos, cartAt(t), 82.0F, 4, 0.0F, -0.15F);
            return Cinema.handheld(Cinema.dutch(shot, -10.0F), t, 0.6F);
        }
        // 5: wide shot of the explosion from behind the player, a big shake.
        Vec3 pos = anchor.subtract(forward.scale(2.5)).add(right.scale(3.0)).add(0.0, 2.2, 0.0);
        float fov = distance < 15.0 ? 70.0F : 55.0F;
        CameraShot shot = Cinema.frame(pos, targetPos.add(0.0, 2.0, 0.0), fov, 5, 0.0F, 0.0F);
        return Cinema.handheld(Cinema.shake(shot, t, IMPACT, 6.0F, 12.0F), t, 0.3F);
    }
}
