package com.betterpvp.dummy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Training dummy (v0.2.0, Etapa A): a target that never dies and shows, above its head, what
 * each hit did (damage, crit, attack charge, blocked, i-frames...). After {@link #RESET_TICKS}
 * without being hit it goes back to full health and to the spot where it was placed.
 *
 * <ul>
 * <li>Right click with armor: wears it. With a shield: holds it in the off hand and blocks.</li>
 * <li>Right click with a Totem of Undying (any death protection item): holds it in the main hand;
 * a lethal hit uses it up like on a player (vanilla's own check), instead of the "never dies"
 * reset. The readout shows TOTEM.</li>
 * <li>Right click with an empty hand: gives the equipment back.</li>
 * <li>Shift + right click with an empty hand: picks the dummy up.</li>
 * </ul>
 *
 * Other systems can add a line to the current hit with {@link #annotate} (e.g. the swap system
 * saying which swap landed and in which tick of the window).
 */
public class TrainingDummy extends Mob {
    /** Ticks without a hit before it heals and goes back to its spot. */
    public static final int RESET_TICKS = 60;
    /** Ticks without a hit before the readout is cleared. */
    public static final int CLEAR_TICKS = 200;
    /** How long a disabled shield stays down (vanilla shield disable: 5 s). */
    public static final int SHIELD_DISABLE_TICKS = 100;

    private static final EntityDataAccessor<Component> DATA_HIT = SynchedEntityData.defineId(TrainingDummy.class, EntityDataSerializers.COMPONENT);
    private static final EntityDataAccessor<Component> DATA_NOTES = SynchedEntityData.defineId(TrainingDummy.class, EntityDataSerializers.COMPONENT);
    private static final EntityDataAccessor<Component> DATA_SESSION = SynchedEntityData.defineId(TrainingDummy.class, EntityDataSerializers.COMPONENT);

    private @Nullable Vec3 anchor;
    private float anchorYaw;
    private long lastHitTime = -1L;
    private boolean resetDone = true;
    private boolean cleared = true;
    private long shieldDisabledUntil;

    // Session (hits since the last reset).
    private long sessionStart;
    private float sessionTotal;
    private int sessionHits;

    // Melee attack info captured just before the hit (DummyEvents).
    private @Nullable Entity pendingAttacker;
    private long pendingTick = -1L;
    private float pendingCharge = -1.0F;
    private boolean pendingCrit;

    // What the current hit did, filled while hurtServer runs.
    private final List<Component> notes = new ArrayList<>();
    private long notesTick = -1L;
    private boolean hurtCalled;
    private float hurtRaw;
    private float hurtDealt;
    private boolean lethal;
    /** The current hit used up a totem. */
    private boolean totemUsed;

    public TrainingDummy(EntityType<? extends TrainingDummy> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HIT, Component.empty());
        builder.define(DATA_NOTES, Component.empty());
        builder.define(DATA_SESSION, Component.empty());
    }

    // ------------------------------------------------------------------ readout (client)

    /** The readout lines, top to bottom (empty lines skipped). */
    public List<Component> readout() {
        List<Component> lines = new ArrayList<>(3);
        for (EntityDataAccessor<Component> line : List.of(DATA_HIT, DATA_NOTES, DATA_SESSION)) {
            Component text = this.entityData.get(line);
            if (!text.getString().isEmpty()) {
                lines.add(text);
            }
        }
        return lines;
    }

    // ------------------------------------------------------------------ placement

    public void setAnchor(Vec3 pos, float yaw) {
        this.anchor = pos;
        this.anchorYaw = yaw;
    }

    public @Nullable Vec3 anchor() {
        return this.anchor;
    }

    // ------------------------------------------------------------------ hit capture (server)

    /** Called by DummyEvents right before a player's melee attack lands on this dummy. */
    void captureAttack(Player attacker, float charge) {
        this.pendingAttacker = attacker;
        this.pendingTick = this.level().getGameTime();
        this.pendingCharge = charge;
        this.pendingCrit = false;
    }

    void captureCrit(boolean crit) {
        this.pendingCrit = crit;
    }

    void captureDealt(float damage) {
        this.hurtDealt = damage;
    }

    /** Adds a line about the hit happening this tick (only shown on a training dummy). */
    public static void annotate(Entity target, Component note) {
        if (target instanceof TrainingDummy dummy && !dummy.level().isClientSide()) {
            long now = dummy.level().getGameTime();
            if (dummy.notesTick != now) {
                dummy.notes.clear();
                dummy.notesTick = now;
            }
            dummy.notes.add(note);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        long now = level.getGameTime();
        this.hurtCalled = false;
        this.hurtRaw = 0.0F;
        this.hurtDealt = 0.0F;
        this.lethal = false;
        boolean iframes = this.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN);
        boolean wasBlocking = this.isBlocking();
        int totems = this.totemCount();
        this.totemUsed = false;

        boolean result = super.hurtServer(level, source, amount);
        if (this.totemCount() < totems) {
            this.totemUsed = true;
        }
        if (this.isDeadOrDying()) {
            // The totem didn't save it after all (cancelled by another mod): back to the reset.
            this.lethal = true;
            this.setHealth(this.getMaxHealth());
        }

        boolean shieldDisabled = wasBlocking && !this.isUsingItem();
        if (shieldDisabled) {
            this.shieldDisabledUntil = now + SHIELD_DISABLE_TICKS;
        }
        this.report(source, amount, iframes, wasBlocking, shieldDisabled, now);
        return result;
    }

    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float damage) {
        this.hurtCalled = true;
        this.hurtRaw = damage;
        super.actuallyHurt(level, source, damage);
        if (this.getHealth() <= 0.0F && !(this.totemCount() > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))) {
            // Never dies: the hit is shown as lethal and the dummy comes back to full health. With
            // a totem, health stays at 0 so vanilla's totem check (right after this) uses it up.
            this.lethal = true;
            this.setHealth(this.getMaxHealth());
        }
    }

    /** Never dies, even if something gets past the checks above. */
    @Override
    public void die(DamageSource source) {
        this.lethal = true;
        this.setHealth(this.getMaxHealth());
    }

    /** Death protection items (Totem of Undying) in its hands. */
    private int totemCount() {
        int count = 0;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = this.getItemInHand(hand);
            if (stack.has(DataComponents.DEATH_PROTECTION)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private void report(DamageSource source, float amount, boolean iframes, boolean wasBlocking, boolean shieldDisabled, long now) {
        this.lastHitTime = now;
        this.resetDone = false;
        this.cleared = false;

        Entity attacker = source.getEntity();
        boolean melee = attacker != null && attacker == source.getDirectEntity() && attacker == this.pendingAttacker
                && this.pendingTick == now;
        boolean blocked = wasBlocking && amount > 0.0F && this.hurtCalled && this.hurtRaw <= 0.0F;

        MutableComponent hit = Component.translatable("betterpvp.dummy.damage", number(this.hurtDealt))
                .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
        if (melee && this.pendingCrit) {
            tag(hit, Component.translatable("betterpvp.dummy.crit").withStyle(ChatFormatting.GOLD));
        }
        if (melee && this.pendingCharge >= 0.0F) {
            tag(hit, Component.translatable("betterpvp.dummy.charge", Math.round(this.pendingCharge * 100.0F))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (this.hurtCalled && this.hurtRaw - this.hurtDealt > 0.05F) {
            tag(hit, Component.translatable("betterpvp.dummy.before_armor", number(this.hurtRaw)).withStyle(ChatFormatting.GRAY));
        }
        if (iframes) {
            tag(hit, Component.translatable(this.hurtCalled ? "betterpvp.dummy.iframes_partial" : "betterpvp.dummy.iframes")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else if (!this.hurtCalled) {
            tag(hit, Component.translatable("betterpvp.dummy.cancelled").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (blocked) {
            tag(hit, Component.translatable("betterpvp.dummy.blocked").withStyle(ChatFormatting.BLUE));
        }
        if (shieldDisabled) {
            tag(hit, Component.translatable("betterpvp.dummy.shield_disabled").withStyle(ChatFormatting.GOLD));
        }
        if (this.lethal) {
            tag(hit, Component.translatable("betterpvp.dummy.lethal").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        if (this.totemUsed) {
            tag(hit, Component.translatable("betterpvp.dummy.totem").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
        }
        this.entityData.set(DATA_HIT, hit);

        MutableComponent noteLine = Component.empty();
        if (this.notesTick == now) {
            for (int i = 0; i < this.notes.size(); i++) {
                if (i > 0) {
                    noteLine.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
                }
                noteLine.append(this.notes.get(i));
            }
            this.notes.clear();
        }
        this.entityData.set(DATA_NOTES, noteLine);

        if (this.hurtDealt > 0.0F) {
            if (this.sessionHits == 0) {
                this.sessionStart = now;
            }
            this.sessionHits++;
            this.sessionTotal += this.hurtDealt;
        }
        this.entityData.set(DATA_SESSION, this.sessionLine(now));

        this.pendingAttacker = null;
        this.pendingTick = -1L;
    }

    private Component sessionLine(long now) {
        if (this.sessionHits == 0) {
            return Component.empty();
        }
        if (this.sessionHits == 1) {
            return Component.translatable("betterpvp.dummy.session_single", number(this.sessionTotal)).withStyle(ChatFormatting.GRAY);
        }
        double seconds = Math.max(0.05, (now - this.sessionStart) / 20.0);
        return Component.translatable("betterpvp.dummy.session", number(this.sessionTotal), this.sessionHits,
                number((float) (this.sessionTotal / seconds))).withStyle(ChatFormatting.GRAY);
    }

    private static void tag(MutableComponent line, Component tag) {
        line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(tag);
    }

    private static String number(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** Shows {@code line} as the readout's main line, for something that isn't a hit (a totem stopping a finisher). */
    public void showLine(Component line) {
        this.entityData.set(DATA_HIT, line);
        this.entityData.set(DATA_NOTES, Component.empty());
        this.lastHitTime = this.level().getGameTime();
        this.resetDone = false;
        this.cleared = false;
    }

    /** Whether its shield is down because it was disabled. */
    public boolean isShieldDisabled() {
        return this.level().getGameTime() < this.shieldDisabledUntil;
    }

    /** Keeps the shield down {@code ticks} longer (Quick Swap "Quebra-Guarda"). */
    public void extendShieldDisable(int ticks) {
        this.shieldDisabledUntil = Math.max(this.shieldDisabledUntil, this.level().getGameTime()) + ticks;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        if (this.anchor == null) {
            this.setAnchor(this.position(), this.getYRot());
        }
        boolean inFinisher = FinisherManager.isInFinisher(this);
        if (!inFinisher) {
            // Always face where it was placed.
            this.setYRot(this.anchorYaw);
            this.setYBodyRot(this.anchorYaw);
            this.setYHeadRot(this.anchorYaw);
        }

        // Shield: keeps it up, except while disabled (by an axe, for example).
        ItemStack offhand = this.getOffhandItem();
        if (offhand.has(DataComponents.BLOCKS_ATTACKS) && !this.isUsingItem() && now >= this.shieldDisabledUntil && !inFinisher
                && !com.betterpvp.combat.Stun.isStunned(this)) {
            this.startUsingItem(InteractionHand.OFF_HAND);
        }

        if (!this.resetDone && this.lastHitTime >= 0L && now - this.lastHitTime >= RESET_TICKS && !inFinisher) {
            this.resetToSpot();
        }
        if (!this.cleared && this.lastHitTime >= 0L && now - this.lastHitTime >= CLEAR_TICKS) {
            this.cleared = true;
            this.entityData.set(DATA_HIT, Component.empty());
            this.entityData.set(DATA_NOTES, Component.empty());
            this.entityData.set(DATA_SESSION, Component.empty());
        }
    }

    /** Full health, no effects, back on its spot; the session starts over. */
    public void resetToSpot() {
        this.resetDone = true;
        this.setHealth(this.getMaxHealth());
        this.removeAllEffects();
        this.clearFire();
        this.setNoGravity(false);
        this.sessionHits = 0;
        this.sessionTotal = 0.0F;
        if (this.anchor != null && this.position().distanceToSqr(this.anchor) > 0.0025) {
            this.setDeltaMovement(Vec3.ZERO);
            this.teleportTo(this.anchor.x, this.anchor.y, this.anchor.z);
        }
    }

    // ------------------------------------------------------------------ equipment and pick up

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (this.level().isClientSide()) {
            return held.isEmpty() || held.has(DataComponents.BLOCKS_ATTACKS) || held.has(DataComponents.DEATH_PROTECTION)
                    || isArmorSlot(this.getEquipmentSlotForItem(held))
                    ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (held.isEmpty()) {
            if (hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }
            if (player.isShiftKeyDown()) {
                this.pickUp(player);
                return InteractionResult.SUCCESS;
            }
            return this.giveEquipmentBack(player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        // The shield goes in the off hand, the totem in the main hand (both can be held at once).
        EquipmentSlot slot = held.has(DataComponents.BLOCKS_ATTACKS) ? EquipmentSlot.OFFHAND
                : held.has(DataComponents.DEATH_PROTECTION) ? EquipmentSlot.MAINHAND : this.getEquipmentSlotForItem(held);
        if (slot != EquipmentSlot.OFFHAND && slot != EquipmentSlot.MAINHAND && !isArmorSlot(slot)) {
            return InteractionResult.PASS; // name tags, leads... keep working
        }
        if (slot == EquipmentSlot.OFFHAND) {
            this.stopUsingItem();
        }
        ItemStack previous = this.getItemBySlot(slot);
        this.setItemSlot(slot, held.copyWithCount(1));
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        if (!previous.isEmpty()) {
            player.getInventory().placeItemBackInInventory(previous);
        }
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    private static boolean isArmorSlot(EquipmentSlot slot) {
        return slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
    }

    private boolean giveEquipmentBack(Player player) {
        boolean any = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = this.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                any = true;
                this.setItemSlot(slot, ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(stack);
            }
        }
        if (any) {
            this.stopUsingItem();
        }
        return any;
    }

    private void pickUp(Player player) {
        this.giveEquipmentBack(player);
        if (!player.getAbilities().instabuild) {
            player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.TRAINING_DUMMY.get()));
        }
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_STAND_BREAK, SoundSource.NEUTRAL, 1.0F, 1.0F);
        this.discard();
    }

    /** /kill: drops itself and its equipment instead of dying. */
    @Override
    public void kill(ServerLevel level) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = this.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                this.spawnAtLocation(level, stack);
                this.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        this.spawnAtLocation(level, new ItemStack(ModItems.TRAINING_DUMMY.get()));
        this.discard();
    }

    @Override
    protected void onBelowWorld() {
        this.discard();
    }

    // ------------------------------------------------------------------ misc

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ARMOR_STAND_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ARMOR_STAND_BREAK;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.anchor != null) {
            output.putBoolean("HasAnchor", true);
            output.putDouble("AnchorX", this.anchor.x);
            output.putDouble("AnchorY", this.anchor.y);
            output.putDouble("AnchorZ", this.anchor.z);
            output.putFloat("AnchorYaw", this.anchorYaw);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (input.getBooleanOr("HasAnchor", false)) {
            this.anchor = new Vec3(input.getDoubleOr("AnchorX", this.getX()), input.getDoubleOr("AnchorY", this.getY()),
                    input.getDoubleOr("AnchorZ", this.getZ()));
            this.anchorYaw = input.getFloatOr("AnchorYaw", this.getYRot());
        }
    }
}
