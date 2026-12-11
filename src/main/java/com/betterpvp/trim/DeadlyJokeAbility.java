package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
import com.betterpvp.config.ServerConfig;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Piada Mortal (v1.3.2; Vex de redstone, Selvagem de ouro, Vex de lápis, Selvagem de redstone: as
 * cores de palhaço), the villain's trick: the player turns truly invisible (as the Silêncio
 * Absoluto) and leaves {@code decoys} copies of itself running off in a fan. Hitting a copy blinds
 * and drains the one who did it ({@link ClownDecoy}).
 */
public final class DeadlyJokeAbility implements TrimAbility {
    public static final String NAME = "deadly_joke";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final double RUN_SPEED = 0.26;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.DEADLY_JOKE;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.DEADLY_JOKE_DURATION.getAsInt() : 80;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.2F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITCH_CELEBRATE, SoundSource.PLAYERS, 0.8F, 1.3F);
        level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY(1.0), player.getZ(), 30, 0.5, 0.6, 0.5, 0.08);
        spawnDecoys(player);
        Stealth.trueInvisibility(player, durationTicks());
        return true;
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        StealthData stealth = Stealth.data(player);
        if (stealth.is(StealthData.Phase.ACTIVE) && stealth.unbreakable) {
            Stealth.end(player);
        }
        for (ClownDecoy decoy : player.level().getEntitiesOfClass(ClownDecoy.class, player.getBoundingBox().inflate(64.0),
                d -> d.owner().equals(player.getUUID()))) {
            decoy.poof(player.level());
        }
    }

    /** The copies, at the player's spot, each running its own way in a fan (one straight ahead). */
    public static List<ClownDecoy> spawnDecoys(ServerPlayer player) {
        int count = ServerConfig.SPEC.isLoaded() ? ServerConfig.DEADLY_JOKE_DECOYS.getAsInt() : 3;
        int life = ServerConfig.SPEC.isLoaded() ? ServerConfig.DEADLY_JOKE_DURATION.getAsInt() : 80;
        double facing = Math.toRadians(player.getYRot() + 90.0F);
        List<ClownDecoy> decoys = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = facing + Math.PI * 2.0 * i / count;
            Vec3 run = new Vec3(Math.cos(angle) * RUN_SPEED, 0.0, Math.sin(angle) * RUN_SPEED);
            ClownDecoy decoy = new ClownDecoy(player, run, life);
            player.level().addFreshEntity(decoy);
            decoys.add(decoy);
        }
        return decoys;
    }
}
