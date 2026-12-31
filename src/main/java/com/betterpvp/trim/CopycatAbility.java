package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Copycat (v1.3.3; Elevador de ferro, Silêncio de diamante, Sentinela de redstone, Costa de ouro):
 * uses what the last player or mob the player killed had.
 * <ul>
 * <li>A player with a trim set or combination: its ability, run as that ability (its own rules,
 * duration and checks; the Copycat's recharge). A Copycat copies what that one had copied.</li>
 * <li>A player without one: its beneficial effects, with the time they had left (up to
 * {@code effectMaxTicks}).</li>
 * <li>A mob: its power ({@link CopycatPowers}): a creeper's blast that spares the player, an
 * enderman's teleport, a blaze's fireballs...</li>
 * </ul>
 * Nothing killed yet, or a mob without a power: it doesn't go off and no recharge is spent. Every
 * player's last kill is kept (so putting the armor on after the kill works), until the server stops.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class CopycatAbility implements TrimAbility {
    public static final String NAME = "copycat";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int COLOR = 0xC8C8D8;

    /** What a kill leaves to copy, and its name for the messages. */
    public sealed interface Copy {
        Component name();
    }

    /** A player's trim ability: its id ("minecraft:vex", "betterpvp:inferno"). */
    public record AbilityCopy(String id, Component name) implements Copy {}

    /** A mob's power. */
    public record PowerCopy(CopycatPowers.Power power, Component name) implements Copy {}

    /** A player's beneficial effects, as they were at its death. */
    public record EffectsCopy(List<MobEffectInstance> effects, Component name) implements Copy {}

    /** A mob without a power (a cow): nothing to use. */
    public record NothingCopy(Component name) implements Copy {}

    private static final Map<UUID, Copy> LAST_KILL = new HashMap<>();
    /** What each player's Copycat runs now (only the ones with a duration). */
    private static final Map<UUID, TrimAbility> RUNNING = new HashMap<>();
    /** How long the copy just started lasts: read by the server right after {@link #activate}. */
    private int startedDuration;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_VEIL;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.MASK;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.COPYCAT;
    }

    @Override
    public int durationTicks() {
        return startedDuration;
    }

    /** That of what it copies. */
    @Override
    public int shownDurationTicks() {
        return -1;
    }

    @Override
    public @Nullable Component refusal(ServerPlayer player) {
        Copy copy = LAST_KILL.get(player.getUUID());
        if (copy == null) {
            return Component.translatable("betterpvp.trim.copycat.nothing");
        }
        if (copy instanceof NothingCopy || copy instanceof EffectsCopy effects && effects.effects().isEmpty()) {
            return Component.translatable("betterpvp.trim.copycat.no_power", copy.name());
        }
        if (copy instanceof AbilityCopy ability) {
            TrimAbility copied = TrimAbilities.byId(ability.id());
            if (copied == null || copied == this || !copied.isEnabled()) {
                return Component.translatable("betterpvp.trim.copycat.no_power", copy.name());
            }
            return copied.refusal(player);
        }
        return null;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        startedDuration = 0;
        Copy copy = LAST_KILL.get(player.getUUID());
        TrimAbility copied;
        String runningAs;
        switch (copy) {
            case AbilityCopy ability -> {
                copied = TrimAbilities.byId(ability.id());
                runningAs = ability.id();
            }
            case PowerCopy power -> {
                copied = power.power();
                runningAs = power.power().id();
            }
            case EffectsCopy effects -> {
                if (effects.effects().isEmpty()) {
                    return false;
                }
                int max = ServerConfig.SPEC.isLoaded() ? ServerConfig.COPYCAT_EFFECT_MAX_TICKS.getAsInt() : 600;
                for (MobEffectInstance effect : effects.effects()) {
                    int ticks = effect.isInfiniteDuration() ? max : Math.min(max, effect.getDuration());
                    player.addEffect(new MobEffectInstance(effect.getEffect(), ticks, effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), true));
                }
                feedback(player, copy);
                return true;
            }
            case null, default -> {
                return false;
            }
        }
        if (copied == null || copied == this || !copied.isEnabled()) {
            return false;
        }
        if (copied.isMovement() && !CopycatPowers.canMove(player)) {
            return false;
        }
        state.running = runningAs;
        if (!copied.activate(player, state)) {
            state.running = "";
            return false;
        }
        startedDuration = Math.max(0, copied.durationTicks());
        if (startedDuration > 0) {
            RUNNING.put(player.getUUID(), copied);
        } else {
            state.running = "";
        }
        feedback(player, copy);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        TrimAbility copied = RUNNING.get(player.getUUID());
        if (copied != null) {
            copied.tick(player, state, age);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        TrimAbility copied = RUNNING.remove(player.getUUID());
        if (copied != null) {
            copied.end(player, state);
        }
    }

    /** What {@code player}'s next Copycat would use, or null (nothing killed yet). */
    public static @Nullable Copy lastKill(ServerPlayer player) {
        return LAST_KILL.get(player.getUUID());
    }

    /** What a kill of {@code victim} leaves to copy. */
    public static Copy copyOf(LivingEntity victim) {
        if (victim instanceof ServerPlayer player) {
            TrimLoadout loadout = TrimLoadout.of(player);
            if (loadout != null && loadout.id().equals(ID)) {
                Copy theirs = LAST_KILL.get(player.getUUID());
                if (theirs != null) {
                    return theirs; // a copy of a copy
                }
            } else if (loadout != null) {
                return new AbilityCopy(loadout.id(), Component.translatable("betterpvp.trim.name." + loadout.name()));
            }
            List<MobEffectInstance> effects = new ArrayList<>();
            for (MobEffectInstance effect : player.getActiveEffects()) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) {
                    effects.add(new MobEffectInstance(effect));
                }
            }
            return new EffectsCopy(List.copyOf(effects), player.getDisplayName());
        }
        Component name = victim.getType().getDescription();
        String alias = CopycatPowers.alias(victim);
        if (alias != null) {
            return new AbilityCopy(alias, name);
        }
        CopycatPowers.Power power = CopycatPowers.of(victim);
        return power != null ? new PowerCopy(power, name) : new NothingCopy(name);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (!event.isCanceled() && event.getSource().getEntity() instanceof ServerPlayer killer && killer != event.getEntity()
                && !(event.getEntity() instanceof com.betterpvp.dummy.TrainingDummy)) {
            LAST_KILL.put(killer.getUUID(), copyOf(event.getEntity()));
        }
    }

    /** Sets {@code player}'s last kill (for the GameTests). */
    public static void remember(ServerPlayer player, @Nullable Copy copy) {
        if (copy == null) {
            LAST_KILL.remove(player.getUUID());
        } else {
            LAST_KILL.put(player.getUUID(), copy);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LAST_KILL.clear();
        RUNNING.clear();
    }

    private static void feedback(ServerPlayer player, Copy copy) {
        ServerLevel level = player.level();
        player.sendOverlayMessage(Component.translatable("betterpvp.trim.copycat.copying", copy.name()).withStyle(ChatFormatting.GRAY));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.2F);
        TrimVisuals.gather(level, TrimVisuals.middle(player), 2.2, 26, COLOR, 0.12);
        LegendaryEffects.shockRing(level, player.position(), 2.4, COLOR, 0);
    }
}
