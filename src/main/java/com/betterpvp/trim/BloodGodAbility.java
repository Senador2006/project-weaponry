package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.util.ParticleBurst;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/**
 * Deus do Sangue (v1.3.2; Focinho de ouro no capacete e nas botas, Costela de redstone no peitoral e
 * na calça): Strength, and every arrow or firework loaded into a crossbow in the player's hands
 * while it lasts becomes a blood-red firework with {@code fireworkExplosions} explosions (7, the
 * most a crafting table makes: 5 + 2 × 7 = 19 damage, in a radius of 5). A crossbow already loaded
 * when it starts turns too.
 */
public final class BloodGodAbility implements TrimAbility {
    public static final String NAME = "blood_god";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int RED = 0xB0101A;
    private static final int DARK_RED = 0x5A0008;
    private static final int BRIGHT_RED = 0xFF3A3A;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.BLOOD_GOD;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.BLOOD_GOD_DURATION.getAsInt() : 400;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        int strength = strengthLevel();
        if (strength > 0) {
            TrimEffects.give(player, MobEffects.STRENGTH, strength, durationTicks());
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PIGLIN_BRUTE_ANGRY, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.4F, 1.6F);
        ParticleBurst.of(new DustParticleOptions(RED, 1.6F), 40, 0.6, 1.0, 0.6, 0.0).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        armCrossbows(player);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        armCrossbows(player);
        if (age % 6 == 0) {
            ParticleBurst.of(new DustParticleOptions(DARK_RED, 1.0F), 2, 0.3, 0.5, 0.3, 0.0).at(player.getX(), player.getY() + 1.0, player.getZ())
                    .send(player.level());
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        int strength = strengthLevel();
        if (strength > 0) {
            TrimEffects.takeBack(player, MobEffects.STRENGTH, strength, state.activeEnd - player.level().getGameTime());
        }
    }

    /** Turns what is loaded in the crossbows in both hands into the blood firework. */
    public static void armCrossbows(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack crossbow = player.getItemInHand(hand);
            if (!crossbow.is(Items.CROSSBOW)) {
                continue;
            }
            ChargedProjectiles loaded = crossbow.get(DataComponents.CHARGED_PROJECTILES);
            if (loaded == null || loaded.isEmpty() || isArmed(loaded)) {
                continue;
            }
            ItemStackTemplate firework = ItemStackTemplate.fromStack(firework());
            List<ItemStackTemplate> items = new ArrayList<>();
            for (int i = 0; i < loaded.items().size(); i++) {
                items.add(firework); // multishot keeps its three
            }
            crossbow.set(DataComponents.CHARGED_PROJECTILES, new ChargedProjectiles(items));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS,
                    0.8F, 0.6F);
        }
    }

    /** Whether everything loaded is already the blood firework. */
    public static boolean isArmed(ChargedProjectiles loaded) {
        for (ItemStack stack : loaded.itemCopies()) {
            Fireworks fireworks = stack.get(DataComponents.FIREWORKS);
            if (!stack.is(Items.FIREWORK_ROCKET) || fireworks == null || fireworks.explosions().size() < explosions()) {
                return false;
            }
        }
        return true;
    }

    /** The blood firework: one gunpowder and {@code fireworkExplosions} stars of red. */
    public static ItemStack firework() {
        List<FireworkExplosion> stars = new ArrayList<>();
        int count = explosions();
        for (int i = 0; i < count; i++) {
            FireworkExplosion.Shape shape = i % 3 == 2 ? FireworkExplosion.Shape.BURST : FireworkExplosion.Shape.LARGE_BALL;
            stars.add(new FireworkExplosion(shape, IntList.of(i % 2 == 0 ? RED : DARK_RED), IntList.of(BRIGHT_RED), true, i == 0));
        }
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS, new Fireworks(1, stars));
        return stack;
    }

    public static int explosions() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.BLOOD_GOD_EXPLOSIONS.getAsInt() : 7;
    }

    private static int strengthLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.BLOOD_GOD_STRENGTH_LEVEL.getAsInt() : 2;
    }
}
