package com.betterpvp.client.finisher;

import java.util.HashMap;
import java.util.Map;

import com.betterpvp.client.animation.ModAnimations;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.registry.ModParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * What a finisher's blow feels like (v1.4.0), the same for every finisher:
 * <ul>
 * <li>the victim takes it: a player's body plays a hit reaction ({@code tools/animations/reactions.py}),
 * any other mob rocks back and shakes;</li>
 * <li>hit-stop: on a strong blow the attacker's animation freezes for a moment and then catches up, so
 * the script's timing doesn't move;</li>
 * <li>a golden ring opens where it lands, and the picture punches in.</li>
 * </ul>
 * A blow is strong when it comes on its own; the ones of a barrage are light.
 */
final class Impact {
    /** Blows closer than this are a barrage. */
    private static final int BARRAGE_TICKS = 8;
    private static final float LIGHT_TICKS = 6.0F;
    private static final float HEAVY_TICKS = 11.0F;
    private static final float LIGHT_LEAN = 8.0F;
    private static final float HEAVY_LEAN = 18.0F;

    private record Blow(long time, boolean heavy, int count) {}

    /** The last blow each victim took. */
    private static final Map<Integer, Blow> LAST = new HashMap<>();
    private static Blow latest;

    /** @param scripted the victim's body is posed by the script right now (lifted, kneeling...): it only shakes. */
    static void hit(ClientLevel level, Entity attacker, Entity target, boolean scripted) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        long now = level.getGameTime();
        Blow previous = LAST.get(target.getId());
        if (previous != null && previous.time == now) {
            return;
        }
        boolean heavy = previous == null || now - previous.time > BARRAGE_TICKS || now < previous.time;
        Blow blow = new Blow(now, heavy, previous == null || heavy ? 0 : previous.count + 1);
        LAST.put(target.getId(), blow);
        latest = blow;

        Vec3 chest = living.position().add(0.0, living.getBbHeight() * 0.62, 0.0);
        Vec3 at = attacker == null ? chest : chest.add(attacker.position().subtract(living.position()).multiply(1.0, 0.0, 1.0)
                .normalize().scale(living.getBbWidth() * 0.55));
        level.addParticle(ModParticles.IMPACT_RING.get(), at.x, at.y, at.z, heavy ? 1.15 : 0.55, 0.0, 0.0);
        if (target instanceof Avatar avatar) {
            ModAnimations.play(avatar, heavy ? scripted ? WeaponAnimations.HIT_GUT : WeaponAnimations.HIT_HEAVY
                    : blow.count % 2 == 0 ? WeaponAnimations.HIT_LEFT : WeaponAnimations.HIT_RIGHT, 1);
        }
        if (heavy && attacker instanceof Avatar avatar) {
            ModAnimations.hitStop(avatar);
        }
    }

    static void clear() {
        LAST.clear();
        latest = null;
    }

    static void forget(int entityId) {
        LAST.remove(entityId);
    }

    /** Whether {@code target} is still rocking from a blow. */
    static boolean isRocking(Entity target, float partialTick) {
        Blow blow = LAST.get(target.getId());
        float age = blow == null ? -1.0F : age(blow, partialTick);
        return age >= 0.0F && age < duration(blow);
    }

    /** Rocks the victim's model back from its feet and shakes it. {@code facing} = 180 - its body yaw. */
    static void pose(PoseStack poses, LivingEntityRenderState state, Entity target, float facing) {
        Blow blow = LAST.get(target.getId());
        if (blow == null) {
            return;
        }
        float age = age(blow, state.partialTick);
        float left = 1.0F - age / duration(blow);
        if (age < 0.0F || left <= 0.0F) {
            return;
        }
        left *= left;
        float shake = (blow.heavy ? 0.05F : 0.03F) * left;
        poses.translate(Mth.sin(age * 5.3F) * shake, 0.0F, Mth.cos(age * 6.1F) * shake);
        if (!(target instanceof Avatar)) { // a player's body has its own reaction
            float lean = (blow.heavy ? HEAVY_LEAN : LIGHT_LEAN) * left * Math.min(1.0F, age * 1.5F) * Mth.cos(age * 0.35F);
            float side = blow.heavy ? 0.0F : (blow.count % 2 == 0 ? 7.0F : -7.0F) * left;
            poses.mulPose(Axis.YP.rotationDegrees(facing));
            poses.mulPose(Axis.XP.rotationDegrees(lean));
            poses.mulPose(Axis.ZP.rotationDegrees(side));
            poses.mulPose(Axis.YP.rotationDegrees(-facing));
        }
    }

    /** How much to narrow the field of view: a quick punch in on each blow. */
    static float zoom(float partialTick) {
        if (latest == null) {
            return 0.0F;
        }
        float age = age(latest, partialTick);
        float length = latest.heavy ? 7.0F : 3.0F;
        if (age < 0.0F || age >= length) {
            return 0.0F;
        }
        float left = 1.0F - age / length;
        return (latest.heavy ? 5.0F : 1.6F) * left * left;
    }

    private static float duration(Blow blow) {
        return blow.heavy ? HEAVY_TICKS : LIGHT_TICKS;
    }

    private static float age(Blow blow, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? -1.0F : level.getGameTime() - blow.time + partialTick;
    }

    private Impact() {}
}
