package com.betterpvp.combat;

import com.betterpvp.registry.ModSounds;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.registry.ModEnchantments;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.network.CombatActionPayload;
import com.betterpvp.network.OffhandAttackPayload;
import com.betterpvp.network.PlayAnimationPayload;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEntities;
import com.mojang.datafixers.util.Pair;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server side of the weapon actions. The server picks targets and deals all damage;
 * the client only says what the player pressed.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ServerCombat {
    private static final long GRACE_TICKS = 2;
    /** Any value above the weapon's cooldown means a full-strength swing. */
    private static final int FULL_ATTACK_STRENGTH = 1000;

    // ------------------------------------------------------------------ packets

    public static void handleAction(CombatActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        // the Bolsa de Combate is a gadget: the gadgets' own switch, not the weapons'
        if (payload.action() == CombatActionPayload.Action.BAG_THROW) {
            com.betterpvp.gadget.CombatBagItem.throwSelected(player);
            return;
        }
        if (payload.action() == CombatActionPayload.Action.BAG_CYCLE) {
            com.betterpvp.gadget.CombatBagItem.cycle(player);
            return;
        }
        // the trims have their own switch too (trims.trimAbilitiesEnabled)
        if (payload.action() == CombatActionPayload.Action.TRIM_ABILITY) {
            com.betterpvp.trim.ServerTrims.activate(player);
            return;
        }
        if (!WeaponRules.isEnabled()) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        switch (payload.action()) {
            case STAB -> stab(player, state);
            case HEAVY_START -> {
                if (WeaponRules.canChargeHeavy(player) && !state.isServerCharging()) {
                    state.heavyChargeStart = player.level().getGameTime();
                    state.heavyBlockTicks = 0;
                    broadcastAnimation(player, WeaponAnimations.heavyCharge(player));
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.HEAVY_CHARGE.get(),
                            SoundSource.PLAYERS, 0.7F, 1.0F);
                }
            }
            case HEAVY_RELEASE -> releaseHeavy(player, state);
            case HEAVY_CANCEL -> cancelHeavy(player, state);
            case MACE_THROW -> throwMace(player, state);
            case PARRY -> ParryMechanics.tryParry(player);
            case BACK_SWAP -> com.betterpvp.backslot.BackSlot.swapWithHand(player);
            case UPPERCUT -> Uppercut.perform(player, GRACE_TICKS);
            case HEAVY_PUNCH -> HeavyPunch.perform(player, GRACE_TICKS);
            case THUNDER_STRIKE -> ThunderHammer.strike(player);
            case KATANA_SLASH -> KatanaSlash.perform(player, GRACE_TICKS);
            case STAFF_SWEEP -> StaffSweep.perform(player, GRACE_TICKS);
            case ATOMIC_SLASH -> AtomicKatana.perform(player, GRACE_TICKS);
            case BAG_THROW, BAG_CYCLE, TRIM_ABILITY -> {
            }
        }
    }

    public static void handleOffhandAttack(OffhandAttackPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !WeaponRules.isEnabled() || !WeaponRules.alternatesHands(player)) {
            return;
        }
        Entity target = player.level().getEntity(payload.entityId());
        if (target == null || target == player || !target.isAlive() || player.isSpectator()
                || !player.isWithinEntityInteractionRange(target, 1.0)) {
            return;
        }
        attackWithOffhand(player, target);
    }

    // ------------------------------------------------------------------ stab

    /** A stab, as if the client had asked for one (also used by the GameTests). */
    public static void doStab(ServerPlayer player) {
        if (WeaponRules.isEnabled()) {
            stab(player, player.getData(ModAttachments.COMBAT));
        }
    }

    private static void stab(ServerPlayer player, CombatState state) {
        if (!WeaponRules.canStab(player, state, GRACE_TICKS)) {
            return;
        }
        ServerLevel level = player.level();
        ItemStack weapon = player.getMainHandItem();
        // Guardiao: a stab right after blocking is a counter-attack: a crit that starts no cooldown.
        boolean counter = DuoMechanics.isCounter(player, level.getGameTime());
        if (counter) {
            player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(weapon)); // the client predicted one
        } else {
            state.stabReadyAt = level.getGameTime() + ServerConfig.STAB_COOLDOWN.getAsInt();
            player.getCooldowns().addCooldown(weapon, ServerConfig.STAB_COOLDOWN.getAsInt());
        }
        broadcastAnimation(player, WeaponAnimations.STAB);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.STAB.get(),
                SoundSource.PLAYERS, 0.9F, 1.0F);
        // Stabbing breaks the stealth like a swing does (Main-gauche); that stab is the ambush.
        boolean ambush = Stealth.ambush(player);

        double reach = player.entityInteractionRange() + ServerConfig.STAB_REACH_BONUS.get();
        LivingEntity target = findTarget(player, reach);
        if (target == null) {
            return;
        }
        if (com.betterpvp.finisher.FinisherManager.tryStabFinisher(player, target)) {
            return; // the stab becomes the stab finisher
        }
        boolean riposte = Riposte.isRiposte(player, target);
        float base = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * ServerConfig.STAB_DAMAGE.get())
                + WeaponRules.STAB_DAMAGE_PER_LEVEL * ModEnchantments.level(level, ModEnchantments.STAB, weapon);
        float crit = counter ? ServerConfig.GUARDIAN_COUNTER_MULTIPLIER.get().floatValue()
                : riposte ? Riposte.MULTIPLIER : 1.0F;
        base *= ambush ? Math.max(crit, Stealth.AMBUSH_MULTIPLIER) : crit;
        DamageSource source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, weapon, target, source, base);
        boolean hurt;
        state.stabbing = true;
        try {
            hurt = target.hurtServer(level, source, damage);
        } finally {
            state.stabbing = false;
        }
        if (hurt) {
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            target.knockback(ServerConfig.STAB_KNOCKBACK.get(), Mth.sin(yaw), -Mth.cos(yaw), source, damage);
            EnchantmentHelper.doPostAttackEffects(level, target, source);
            player.setLastHurtMob(target);
            weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 8, 0.2, 0.2, 0.2, 0.2);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
            if (riposte) {
                Riposte.landed(player, target); // also Guardião's counter, if set up
            } else if (counter) {
                DuoMechanics.onCounterHit(player, target);
            }
        }
    }

    // ------------------------------------------------------------------ mace chain

    private static void throwMace(ServerPlayer player, CombatState state) {
        ItemStack mace = player.getMainHandItem();
        if (!WeaponRules.isMace(mace) || player.isSpectator() || state.maceChainId >= 0
                || player.getCooldowns().isOnCooldown(mace)) {
            return;
        }
        ServerLevel level = player.level();
        MaceChainEntity chain = new MaceChainEntity(ModEntities.MACE_CHAIN.get(), level);
        chain.launch(player, mace);
        level.addFreshEntity(chain);
        state.maceChainId = chain.getId();
        player.setData(ModAttachments.MACE_THROWN, Boolean.TRUE);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(),
                SoundSource.PLAYERS, 0.6F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MACE_THROW.get(),
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ heavy attack

    private static void releaseHeavy(ServerPlayer player, CombatState state) {
        if (!state.isServerCharging()) {
            return;
        }
        long elapsed = player.level().getGameTime() - state.heavyChargeStart + GRACE_TICKS;
        state.heavyChargeStart = -1;
        // Muralha: charged behind the shield (the client lowers it right before the release, so count the ticks).
        boolean chargedBlocking = state.heavyBlockTicks * 2 >= elapsed;
        float charge = Math.min(1.0F, (float) elapsed / WeaponRules.heavyChargeTicks(player));
        float multiplier = WeaponRules.heavyMultiplier(charge,
                ModEnchantments.level(player.level(), ModEnchantments.HEAVY_SLASH, player.getMainHandItem()));
        if (multiplier > 0.0F && AbyssBlade.holds(player)) {
            broadcastAnimation(player, WeaponAnimations.ABYSS_BLADE_SPIN);
            AbyssBlade.spin(player, multiplier); // Giro
            return;
        }
        if (multiplier > 0.0F && Earthbreaker.holds(player)) {
            broadcastAnimation(player, WeaponAnimations.EARTHBREAKER_QUAKE);
            Earthbreaker.quake(player, multiplier, charge); // Terremoto
            return;
        }
        if (multiplier <= 0.0F || !WeaponRules.isAxe(player.getMainHandItem())) {
            broadcastAnimation(player, null);
            return;
        }
        broadcastAnimation(player, WeaponAnimations.HEAVY_SWING);
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.HEAVY_SWING.get(),
                SoundSource.PLAYERS, 1.0F, 0.8F + 0.3F * charge);
        if (chargedBlocking && WeaponRules.isBulwark(player) && Combos.isPerkActive(player, ComboType.BULWARK)) {
            DuoMechanics.shieldCharge(player); // Muralha perk
        }
        LivingEntity target = findTarget(player, player.entityInteractionRange());
        if (target == null) {
            return;
        }
        // The G charge replaces the vanilla attack cooldown: without this, any recent click (or
        // anything that reset the cooldown) scales the swing down to as little as 20% damage.
        float strengthBefore = player.getAttackStrengthScale(0.5F);
        player.attackStrengthTicker = FULL_ATTACK_STRENGTH;
        float healthBefore = target.getHealth();
        state.pendingDamageMultiplier = multiplier;
        try {
            player.attack(target);
        } finally {
            state.pendingDamageMultiplier = 1.0F;
        }
        ComboType combo = DuoMechanics.heavyCombo(player, chargedBlocking);
        if (target.getHealth() < healthBefore && combo != null) {
            Combos.hit(player, combo, target); // only landed heavy attacks count
        }
        BetterPvP.LOGGER.debug("Heavy attack: charge={} multiplier={} vanillaStrengthBefore={} damageDealt={}",
                charge, multiplier, strengthBefore, healthBefore - target.getHealth());
        float knockback = (float) (ServerConfig.HEAVY_KNOCKBACK.get() * charge);
        if (knockback > 0.0F) {
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            target.knockback(knockback, Mth.sin(yaw), -Mth.cos(yaw), player.damageSources().playerAttack(player), 0.0F);
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.HEAVY_HIT.get(),
                SoundSource.PLAYERS, 0.6F + 0.5F * charge, 1.0F);
    }

    private static void cancelHeavy(ServerPlayer player, CombatState state) {
        if (state.isServerCharging()) {
            state.heavyChargeStart = -1;
            broadcastAnimation(player, null);
        }
    }

    /** A heavy attack already hits harder than a crit; don't let a falling crit stack on top. */
    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        if (event.getEntity().getData(ModAttachments.COMBAT).pendingDamageMultiplier != 1.0F) {
            event.setCriticalHit(false);
        }
    }

    /** Applies the heavy attack multiplier to the hit currently being performed. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player attacker && !attacker.level().isClientSide()) {
            float multiplier = attacker.getData(ModAttachments.COMBAT).pendingDamageMultiplier;
            if (multiplier != 1.0F) {
                event.setAmount(event.getAmount() * multiplier);
            }
        }
    }

    // ------------------------------------------------------------------ dual wielding

    /**
     * Performs a vanilla attack with the off-hand weapon: the two hand stacks and their attack
     * attribute modifiers are swapped just for the duration of the attack, so damage, enchantments,
     * crits and durability all come from the off-hand weapon. Restored before the tick ends, so
     * no equipment change is ever sent to clients.
     */
    private static void attackWithOffhand(ServerPlayer player, Entity target) {
        Inventory inventory = player.getInventory();
        int mainSlot = inventory.getSelectedSlot();
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        List<Pair<Holder<Attribute>, AttributeModifier>> mainModifiers = handModifiers(main);
        List<Pair<Holder<Attribute>, AttributeModifier>> offModifiers = handModifiers(off);

        applyModifiers(player, mainModifiers, false);
        applyModifiers(player, offModifiers, true);
        inventory.setItem(mainSlot, off);
        inventory.setItem(Inventory.SLOT_OFFHAND, main);
        try {
            player.attack(target);
        } finally {
            ItemStack usedOff = inventory.getItem(mainSlot); // may have broken
            inventory.setItem(mainSlot, main);
            inventory.setItem(Inventory.SLOT_OFFHAND, usedOff);
            applyModifiers(player, offModifiers, false);
            applyModifiers(player, mainModifiers, true);
        }
    }

    private static List<Pair<Holder<Attribute>, AttributeModifier>> handModifiers(ItemStack stack) {
        List<Pair<Holder<Attribute>, AttributeModifier>> list = new ArrayList<>();
        if (!stack.isEmpty()) {
            stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> list.add(Pair.of(attribute, modifier)));
        }
        return list;
    }

    private static void applyModifiers(Player player, List<Pair<Holder<Attribute>, AttributeModifier>> modifiers, boolean add) {
        for (Pair<Holder<Attribute>, AttributeModifier> pair : modifiers) {
            AttributeInstance instance = player.getAttribute(pair.getFirst());
            if (instance != null) {
                instance.removeModifier(pair.getSecond().id());
                if (add) {
                    instance.addTransientModifier(pair.getSecond());
                }
            }
        }
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (state.isServerCharging() && !WeaponRules.canChargeHeavy(player)) {
            cancelHeavy((ServerPlayer) player, state);
        }
        if (state.isServerCharging() && player.isBlocking()) {
            state.heavyBlockTicks++;
        }
        WeaponRules.updateAttributeModifiers(player, state.isServerCharging());
        // Safety: if the thrown mace vanished some other way (chunk unload...), give the mace back.
        if (state.maceChainId >= 0 && !(player.level().getEntity(state.maceChainId) instanceof MaceChainEntity)) {
            state.maceChainId = -1;
            player.setData(ModAttachments.MACE_THROWN, Boolean.FALSE);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** First living entity along the player's view, stopping at blocks. */
    static LivingEntity findTarget(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(range));
        HitResult blockHit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() != HitResult.Type.MISS) {
            end = blockHit.getLocation();
        }
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, searchBox,
                entity -> entity instanceof LivingEntity && entity.isAlive() && entity.isPickable() && !entity.isSpectator(),
                eye.distanceToSqr(end));
        return hit != null ? (LivingEntity) hit.getEntity() : null;
    }

    /** Tells everyone tracking {@code player} (but not the player) to play or stop an animation. */
    static void broadcastAnimation(ServerPlayer player, Identifier animation) {
        broadcastAnimation(player, animation, false);
    }

    /** {@code self}: also to the player itself, for animations its client can't predict (the Fúria starting). */
    public static void broadcastAnimation(ServerPlayer player, Identifier animation, boolean self) {
        PlayAnimationPayload payload = new PlayAnimationPayload(player.getId(), Optional.ofNullable(animation));
        // Players without the mod's channel (no mod installed) are skipped instead of failing the send.
        for (ServerPlayer other : player.level().getChunkSource().chunkMap.getPlayers(player.chunkPosition(), false)) {
            if ((self || other != player) && other.connection.hasChannel(payload)) {
                PacketDistributor.sendToPlayer(other, payload);
            }
        }
    }

    private ServerCombat() {}
}
