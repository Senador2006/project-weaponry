package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.StealthData.Phase;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.movement.SilentSteps;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Furtividade, the dagger's action (v0.3.0, Etapa B).
 *
 * <ul>
 * <li><b>Charge:</b> crouching, not sprinting (crouching while sprinting is the Slide) and holding
 * a dagger for {@code stealthChargeTicks} (3 s); walking crouched is fine.</li>
 * <li><b>Invisible for real</b> to other players (body, armor, held item, name, shadow: the
 * client side is StealthClient) and to mobs, which drop the player as a target and can't pick
 * it again.</li>
 * <li><b>Ends</b> on attacking, letting go of {@code Shift}, taking damage, switching items or
 * sprinting, and after {@code stealthMaxTicks} (15 s). Then a Reload Time of
 * {@code stealthReloadTicks} (10 s).</li>
 * <li><b>Counterplay:</b> light particles about once a second while walking, footstep sounds
 * (vanilla mutes them while crouching; here they play, unless the boots have Silencioso), the Glowing effect reveals the player
 * and the hitbox stays where it is.</li>
 * <li><b>Emboscada:</b> the attack that breaks the stealth is always a crit (a stab too).</li>
 * <li><b>Main-gauche:</b> the dagger in the off hand also charges it, and its perk makes the
 * player vanish without crouching ({@link #vanish}).</li>
 * <li><b>Silêncio Absoluto</b> (trim combination, v1.3.1): {@link #trueInvisibility}, the same
 * invisibility that nothing but its time (or a reveal) ends.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Stealth {
    /** Crit multiplier of the ambush (a vanilla crit). */
    public static final float AMBUSH_MULTIPLIER = 1.5F;
    /** Blocks walked between two footstep sounds, and between two puffs of trail particles. */
    private static final double STEP_EVERY = 1.2;
    private static final double TRAIL_EVERY = 1.0;
    /** How far mobs are told to forget the player when it vanishes. */
    private static final double FORGET_RADIUS = 48.0;

    public static StealthData data(Player player) {
        return player.getData(ModAttachments.STEALTH);
    }

    /** Invisible right now (to players and mobs). The Glowing effect reveals. */
    public static boolean isHidden(LivingEntity entity) {
        return entity instanceof Player player && data(player).is(Phase.ACTIVE) && !player.hasEffect(MobEffects.GLOWING);
    }

    /** Ticks of crouching needed to vanish (shorter with Gêmeas). */
    public static int chargeTicks(Player player) {
        return WeaponRules.isTwins(player) ? ServerConfig.TWINS_STEALTH_CHARGE_TICKS.getAsInt() : ServerConfig.STEALTH_CHARGE_TICKS.getAsInt();
    }

    /** Crouching (not sprinting, not sliding) with a dagger in the main hand, or in the off hand with Main-gauche. */
    public static boolean canCharge(Player player) {
        return WeaponRules.isEnabled()
                && !player.isSpectator()
                && (WeaponRules.isDagger(player.getMainHandItem()) || WeaponRules.isMainGauche(player))
                && player.isShiftKeyDown()
                && !player.isSprinting()
                && !player.getData(ModAttachments.MOVEMENT).isSliding()
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.isSwimming();
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /**
     * One server tick of the stealth. Phases count their own ticks ({@link StealthData#ticks}), so
     * "60 ticks crouched" means 60 calls in a row with the conditions met.
     */
    public static void tick(ServerPlayer player) {
        StealthData data = data(player);
        long now = player.level().getGameTime();
        switch (data.phase) {
            case IDLE -> {
                if (canCharge(player)) {
                    set(player, data, Phase.CHARGING, now, chargeTicks(player));
                    data.slot = player.getInventory().getSelectedSlot();
                    countCharge(player, data, now);
                }
            }
            case CHARGING -> {
                if (!canCharge(player) || player.getInventory().getSelectedSlot() != data.slot) {
                    set(player, data, Phase.IDLE, now, 1);
                } else {
                    countCharge(player, data, now);
                }
            }
            case ACTIVE -> {
                if (data.unbreakable) {
                    if (++data.ticks >= data.length) {
                        end(player);
                    }
                } else if (!data.shadow && !canCharge(player) || player.getInventory().getSelectedSlot() != data.slot || ++data.ticks >= data.length) {
                    end(player);
                } else {
                    trail(player, data);
                }
            }
            case RELOAD -> {
                if (++data.ticks >= data.length) {
                    set(player, data, Phase.IDLE, now, 1);
                }
            }
        }
    }

    /** This tick crouched counts: after {@code length} of them the player vanishes. */
    private static void countCharge(ServerPlayer player, StealthData data, long now) {
        if (++data.ticks >= data.length) {
            activate(player, data, now);
        }
    }

    private static void activate(ServerPlayer player, StealthData data, long now) {
        activate(player, data, now, ServerConfig.STEALTH_MAX_TICKS.getAsInt(), false, false);
    }

    /**
     * Passo das Sombras (Main-gauche perk): the player vanishes right away, from any phase, for
     * {@code ticks}. It doesn't need crouching; attacking, taking damage or switching items still end it.
     */
    public static void vanish(ServerPlayer player, int ticks) {
        StealthData data = data(player);
        data.slot = player.getInventory().getSelectedSlot();
        activate(player, data, player.level().getGameTime(), ticks, true, false);
    }

    /**
     * Silêncio Absoluto (trim combination, v1.3.1): invisible for {@code ticks} whatever the player
     * does: attacking, taking damage or switching items don't end it, and there is no trail. Only a
     * reveal ({@link #end}: the Sentinela, the glow ink) or the Glowing effect shows the player.
     */
    public static void trueInvisibility(ServerPlayer player, int ticks) {
        StealthData data = data(player);
        data.slot = player.getInventory().getSelectedSlot();
        activate(player, data, player.level().getGameTime(), ticks, true, true);
    }

    private static void activate(ServerPlayer player, StealthData data, long now, int length, boolean shadow, boolean unbreakable) {
        data.unbreakable = unbreakable; // before set(): it is synced
        set(player, data, Phase.ACTIVE, now, length);
        data.shadow = shadow;
        data.stepDistance = 0.0;
        data.trailDistance = 0.0;
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.DAGGER_STEALTH_IN.get(),
                SoundSource.PLAYERS, 0.5F, 1.0F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY(0.4), player.getZ(), 6, 0.25, 0.3, 0.25, 0.01);
        // Mobs chasing the player lose it.
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FORGET_RADIUS),
                mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
        }
    }

    /** Leaves the stealth (if invisible or charging) and starts the Reload Time when it was invisible. */
    public static void end(ServerPlayer player) {
        StealthData data = data(player);
        long now = player.level().getGameTime();
        if (data.is(Phase.CHARGING)) {
            set(player, data, Phase.IDLE, now, 1);
            return;
        }
        if (!data.is(Phase.ACTIVE)) {
            return;
        }
        if (data.unbreakable) {
            data.unbreakable = false; // the trim's: no Reload Time for the dagger
            set(player, data, Phase.IDLE, now, 1);
        } else {
            set(player, data, Phase.RELOAD, now, Math.max(1, ServerConfig.STEALTH_RELOAD_TICKS.getAsInt()));
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.DAGGER_STEALTH_OUT.get(),
                SoundSource.PLAYERS, 0.7F, 1.0F);
        level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(0.5), player.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
    }

    private static void set(ServerPlayer player, StealthData data, Phase phase, long now, int length) {
        data.phase = phase;
        data.ticks = 0;
        data.since = now;
        data.length = length;
        player.syncData(ModAttachments.STEALTH);
    }

    /** Footsteps and a faint trail of particles while walking invisible. */
    private static void trail(ServerPlayer player, StealthData data) {
        double moved = Math.sqrt((player.getX() - player.xo) * (player.getX() - player.xo)
                + (player.getZ() - player.zo) * (player.getZ() - player.zo));
        if (moved < 1.0E-3 || !player.onGround()) {
            return;
        }
        ServerLevel level = player.level();
        data.stepDistance += moved;
        data.trailDistance += moved;
        if (data.stepDistance >= STEP_EVERY) {
            data.stepDistance = 0.0;
            BlockPos below = player.getOnPos();
            BlockState state = level.getBlockState(below);
            if (!state.isAir() && !SilentSteps.isSilent(player)) {
                SoundType sound = state.getSoundType(level, below, player);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), sound.getStepSound(), SoundSource.PLAYERS,
                        sound.getVolume() * 0.15F, sound.getPitch());
            }
        }
        if (data.trailDistance >= TRAIL_EVERY) {
            data.trailDistance = 0.0;
            level.sendParticles(ParticleTypes.WHITE_ASH, player.getX(), player.getY(0.5), player.getZ(), 4, 0.25, 0.4, 0.25, 0.0);
        }
    }

    // ------------------------------------------------------------------ what ends it

    /** Attacking ends the stealth; that attack is the ambush (a crit). Runs before the other attack listeners. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ambush(player);
        }
    }

    /** An attack (a swing or a stab) while invisible: ends the stealth and returns true if it's an ambush. */
    public static boolean ambush(ServerPlayer player) {
        if (!data(player).is(Phase.ACTIVE) || data(player).unbreakable) {
            return false; // the Silêncio Absoluto's invisibility outlasts the attack (and isn't an ambush)
        }
        data(player).ambushTick = player.level().getGameTime();
        end(player);
        return true;
    }

    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() && data(player).ambushTick == player.level().getGameTime()) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(Math.max(AMBUSH_MULTIPLIER, event.getDamageMultiplier()));
        }
    }

    /** Taking damage ends the stealth (or the charge). */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && Math.max(event.getInflictedDamage(), event.getHealthDamage()) > 0.0F
                && !data(player).unbreakable) {
            end(player);
        }
    }

    /** Mobs can't pick an invisible player as a target. */
    @SubscribeEvent
    static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && isHidden(event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    private Stealth() {}
}
