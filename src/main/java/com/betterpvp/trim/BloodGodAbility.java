package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.phys.Vec3;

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
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_ROAR;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.DROP;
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
        LegendaryEffects.scatter(level, ModParticles.BLOOD.get(), player, 45, 0.28);
        TrimVisuals.fireRing(level, player.position(), 0.8, 22, RED, 0.27);
        LegendaryEffects.shockRing(level, player.position(), 3.4, RED, 0);
        LegendaryEffects.shockRing(level, player.position(), 2.0, DARK_RED, 4);
        armCrossbows(player);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        armCrossbows(player);
        if (age % 6 == 0) {
            TrimVisuals.flames(player.level(), player.position().add(0.0, 0.4, 0.0), 2, 0.4, 0.35, RED, 0.16);
            ParticleBurst.of(ModParticles.BLOOD.get(), 1, 0.3, 0.2, 0.3, 0.0).at(player.getX(), player.getY() + 0.8, player.getZ()).send(player.level());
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
            Vec3 bow = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0.0, -0.4, 0.0);
            TrimVisuals.motes(player.level(), bow, 8, 0.25, 0.1, BRIGHT_RED, 0.08);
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
