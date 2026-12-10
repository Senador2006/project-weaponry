package com.betterpvp.registry;

import java.util.function.Supplier;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.CombatState;
import com.betterpvp.combo.ComboData;
import com.betterpvp.movement.MovementState;

import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, BetterPvP.MODID);

    /** Cooldowns and in-progress abilities. Not saved, not synced (each side keeps its own). */
    public static final Supplier<AttachmentType<MovementState>> MOVEMENT = ATTACHMENTS.register("movement",
            () -> AttachmentType.builder(MovementState::new).build());

    /** Stab cooldown, heavy attack charge, dual wield alternation. Not saved, not synced. */
    public static final Supplier<AttachmentType<CombatState>> COMBAT = ATTACHMENTS.register("combat",
            () -> AttachmentType.builder(CombatState::new).build());

    /**
     * Whether the player is sliding, synced to other players so they render the slide pose.
     * Not sent to the sliding player itself, whose client already predicts it.
     */
    public static final Supplier<AttachmentType<Boolean>> SLIDING = ATTACHMENTS.register("sliding",
            () -> AttachmentType.builder(() -> Boolean.FALSE)
                    .sync((holder, to) -> holder != to, ByteBufCodecs.BOOL)
                    .build());

    /**
     * Game time until which this entity can't be finished: a totem it held cancelled a finisher
     * (FinisherManager). Synced to everyone so the "finishable" marker stays off meanwhile.
     */
    public static final Supplier<AttachmentType<Long>> FINISHER_IMMUNE_UNTIL = ATTACHMENTS.register("finisher_immune_until",
            () -> AttachmentType.builder(() -> 0L)
                    .sync(ByteBufCodecs.VAR_LONG)
                    .build());

    /** Whether the player's mace is out on its chain. Synced to everyone (the owner too) to hide the held mace. */
    public static final Supplier<AttachmentType<Boolean>> MACE_THROWN = ATTACHMENTS.register("mace_thrown",
            () -> AttachmentType.builder(() -> Boolean.FALSE)
                    .sync(ByteBufCodecs.BOOL)
                    .build());

    /**
     * Flags on arrows shot by enchanted crossbows (Grappling Hook, Double Arrow). Not saved; synced
     * to everyone so clients can draw the grappling hook's rope.
     */
    public static final Supplier<AttachmentType<Integer>> ARROW_FLAGS = ATTACHMENTS.register("arrow_flags",
            () -> AttachmentType.builder(() -> 0)
                    .sync(ByteBufCodecs.VAR_INT)
                    .build());

    /** Parry window and Reload Time. Owned by the server, synced only to the owning player. */
    public static final Supplier<AttachmentType<com.betterpvp.combat.ParryData>> PARRY = ATTACHMENTS.register("parry",
            () -> AttachmentType.builder(com.betterpvp.combat.ParryData::new)
                    .sync((holder, to) -> holder == to, com.betterpvp.combat.ParryData.STREAM_CODEC)
                    .build());

    /** Combo counters, perks and reload times. Owned by the server, synced only to the owning player. */
    public static final Supplier<AttachmentType<ComboData>> COMBOS = ATTACHMENTS.register("combos",
            () -> AttachmentType.builder(ComboData::new)
                    .sync((holder, to) -> holder == to, ComboData.STREAM_CODEC)
                    .build());

    /** Quick Swap windows and Reload Times. Owned by the server, synced only to the owning player. */
    public static final Supplier<AttachmentType<com.betterpvp.swap.SwapData>> SWAPS = ATTACHMENTS.register("swaps",
            () -> AttachmentType.builder(com.betterpvp.swap.SwapData::new)
                    .sync((holder, to) -> holder == to, com.betterpvp.swap.SwapData.STREAM_CODEC)
                    .build());

    /**
     * Quick Swap stun (Quebra-Guarda, Arpão, Abalo): game time until which this entity is stunned.
     * Synced (v1.1.0): the player's own client predicts Dash/Double Jump/Slide and must refuse them too.
     */
    public static final Supplier<AttachmentType<Long>> STUNNED_UNTIL = ATTACHMENTS.register("stunned_until",
            () -> AttachmentType.builder(() -> 0L)
                    .sync(ByteBufCodecs.VAR_LONG)
                    .build());

    /**
     * Grudado (Frasco de Mel, v1.1.0): game time until which this entity is stuck in honey. Renewed
     * every tick it stands in a puddle, so it ends right after leaving. Synced, like the Enredado.
     */
    public static final Supplier<AttachmentType<Long>> STICKY_UNTIL = ATTACHMENTS.register("sticky_until",
            () -> AttachmentType.builder(() -> 0L)
                    .sync(ByteBufCodecs.VAR_LONG)
                    .build());

    /**
     * Game time until which this entity is Enredado (Novelo de Teia, v1.1.0). Synced to everyone:
     * the player's own client predicts Dash/Double Jump/Slide and must refuse them too.
     */
    public static final Supplier<AttachmentType<Long>> ENTANGLED_UNTIL = ATTACHMENTS.register("entangled_until",
            () -> AttachmentType.builder(() -> 0L)
                    .sync(ByteBufCodecs.VAR_LONG)
                    .build());

    /**
     * Katana Atômica (v1.2.0): the Átomo's circle around its owner (center and times). Synced to
     * everyone: the owner's own client refuses Dash/Double Jump/Slide in it, and everyone hides the owner.
     */
    public static final Supplier<AttachmentType<com.betterpvp.combat.AtomicZone>> ATOMIC_ZONE = ATTACHMENTS.register("atomic_zone",
            () -> AttachmentType.builder(() -> com.betterpvp.combat.AtomicZone.NONE)
                    .sync(com.betterpvp.combat.AtomicZone.STREAM_CODEC)
                    .build());

    /** BackSlot: the weapons shown on a player's body. Picked by the server, synced to everyone (the owner too). */
    public static final Supplier<AttachmentType<com.betterpvp.backslot.BackItems>> BACK_ITEMS = ATTACHMENTS.register("back_items",
            () -> AttachmentType.builder(() -> com.betterpvp.backslot.BackItems.EMPTY)
                    .sync(com.betterpvp.backslot.BackItems.STREAM_CODEC)
                    .build());

    /**
     * BackSlot Fase 2: the item in the back slot (inventory, above the off hand). Saved with the
     * player; kept on respawn (with keepInventory; otherwise it's dropped on death first). The
     * client gets it through the inventory menu sync.
     */
    public static final Supplier<AttachmentType<net.minecraft.world.item.ItemStack>> BACK_SLOT = ATTACHMENTS.register("back_slot",
            () -> AttachmentType.builder(() -> net.minecraft.world.item.ItemStack.EMPTY)
                    .serialize(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC.fieldOf("item"), stack -> !stack.isEmpty())
                    .copyOnDeath()
                    .build());

    /**
     * Dagger stealth (Furtividade, v0.3.0). Owned by the server, synced to everyone (the owner
     * too): other clients hide the player while it's invisible, the owner draws the charge bar.
     */
    public static final Supplier<AttachmentType<com.betterpvp.combat.StealthData>> STEALTH = ATTACHMENTS.register("stealth",
            () -> AttachmentType.builder(com.betterpvp.combat.StealthData::new)
                    .sync(com.betterpvp.combat.StealthData.STREAM_CODEC)
                    .build());

    /** Sangramento: entity id of who caused the bleeding (-1 = nobody), for its kill credit (server only). */
    public static final Supplier<AttachmentType<Integer>> BLEEDING_CAUSE = ATTACHMENTS.register("bleeding_cause",
            () -> AttachmentType.builder(() -> -1).build());

    /** Trident perk: game time until which this entity is frozen in the air (server only). */
    public static final Supplier<AttachmentType<Long>> FROZEN_UNTIL = ATTACHMENTS.register("frozen_until",
            () -> AttachmentType.builder(() -> 0L).build());

    /**
     * Trims for the Win (v1.3.0): recharges by pattern, the running ability and the warm-up. Owned
     * by the server, synced only to the owning player; the recharges are saved and kept on death.
     */
    public static final Supplier<AttachmentType<com.betterpvp.trim.TrimState>> TRIMS = ATTACHMENTS.register("trims",
            () -> AttachmentType.builder(com.betterpvp.trim.TrimState::new)
                    .serialize(com.betterpvp.trim.TrimState.SAVE_CODEC, state -> !state.cooldowns.isEmpty())
                    .sync((holder, to) -> holder == to, com.betterpvp.trim.TrimState.STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    /** Karma (v1.3.1): harmless creatures and players killed in the current period, for the Custos Legis. Saved, server only. */
    public static final Supplier<AttachmentType<com.betterpvp.trim.Karma.Count>> KARMA = ATTACHMENTS.register("karma",
            () -> AttachmentType.builder(() -> com.betterpvp.trim.Karma.Count.NONE)
                    .serialize(com.betterpvp.trim.Karma.Count.CODEC.fieldOf("karma"), count -> count.kills() > 0)
                    .copyOnDeath()
                    .build());

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    private ModAttachments() {}
}
