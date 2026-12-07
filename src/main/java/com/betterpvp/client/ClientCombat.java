package com.betterpvp.client;

import com.betterpvp.client.finisher.FinisherClient;
import com.betterpvp.BetterPvP;
import com.betterpvp.client.animation.ModAnimations;
import com.betterpvp.combat.CombatState;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.network.CombatActionPayload;
import com.betterpvp.network.CombatActionPayload.Action;
import com.betterpvp.network.OffhandAttackPayload;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Client side of the weapon actions: turns clicks/keys into stab, off-hand hits and heavy
 * attacks, plays the local animation right away and tells the server.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class ClientCombat {
    private static final int ANIMATION_FADE_TICKS = 1;
    private static final int CHARGE_FADE_TICKS = 3;
    /** stab.json lasts 0.35 s = 7 ticks; +1 so the last frame is shown. */
    private static final int STAB_FIRST_PERSON_TICKS = 8;
    /** scythe_uppercut.json lasts 0.45 s = 9 ticks; +1 so the last frame is shown. */
    private static final int UPPERCUT_FIRST_PERSON_TICKS = 10;
    /** glove_heavy.json lasts 0.4 s = 8 ticks; +1 so the last frame is shown. */
    private static final int HEAVY_PUNCH_FIRST_PERSON_TICKS = 9;

    // ------------------------------------------------------------------ mouse buttons

    @SubscribeEvent
    static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !WeaponRules.isEnabled()) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        boolean maceOut = player.getData(ModAttachments.MACE_THROWN);
        if (maceOut && WeaponRules.isMace(player.getMainHandItem()) && (event.isAttack() || event.isUseItem())) {
            // The mace is out on its chain: it can't hit or be thrown again until it's back.
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND) {
            if (com.betterpvp.combat.ThunderHammer.holds(player)) {
                handleThunderStrike(event, minecraft, player);
            } else if (WeaponRules.isMace(player.getMainHandItem())) {
                handleMaceThrow(event, minecraft, player);
            } else if (com.betterpvp.combat.AtomicKatana.holds(player)) {
                handleSlashAction(event, minecraft, player, Action.ATOMIC_SLASH,
                        com.betterpvp.combat.AtomicKatana.canSlash(player, state, 0), 0, WeaponAnimations.ATOMIC_SLASH);
            } else if (WeaponRules.isKatana(player.getMainHandItem())) {
                boolean ready = com.betterpvp.combat.KatanaSlash.canSlash(player, state, 0);
                int cooldown = com.betterpvp.combat.KatanaSlash.cooldownTicks(player);
                if (handleSlashAction(event, minecraft, player, Action.KATANA_SLASH, ready, cooldown, WeaponAnimations.KATANA_SLASH)) {
                    state.katanaSlashReadyAt = player.level().getGameTime() + cooldown;
                }
            } else if (WeaponRules.isStaff(player.getMainHandItem())) {
                boolean ready = com.betterpvp.combat.StaffSweep.canSweep(player, state, 0);
                int cooldown = com.betterpvp.combat.StaffSweep.cooldownTicks();
                if (handleSlashAction(event, minecraft, player, Action.STAFF_SWEEP, ready, cooldown, WeaponAnimations.STAFF_SWEEP)) {
                    state.staffSweepReadyAt = player.level().getGameTime() + cooldown;
                }
            } else if (WeaponRules.isScythe(player.getMainHandItem())) {
                handleUppercut(event, minecraft, player, state);
            } else if (WeaponRules.isGlove(player.getMainHandItem())) {
                handleHeavyPunch(event, minecraft, player, state);
            } else {
                handleUse(event, minecraft, player, state);
            }
        } else if (event.isAttack()) {
            handleAttack(event, minecraft, player, state);
        }
    }

    /** Right click with a mace = throw it on its chain. */
    private static void handleMaceThrow(InputEvent.InteractionKeyMappingTriggered event, Minecraft minecraft, LocalPlayer player) {
        if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK
                && isInteractiveBlock(minecraft, blockHit.getBlockPos())) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            return;
        }
        player.swing(InteractionHand.MAIN_HAND);
        ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.MACE_THROW));
    }

    /** Right click with the Martelo do Trovão = Raio (the server picks the target; no target, no cooldown). */
    private static void handleThunderStrike(InputEvent.InteractionKeyMappingTriggered event, Minecraft minecraft, LocalPlayer player) {
        if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK
                && isInteractiveBlock(minecraft, blockHit.getBlockPos())) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            return;
        }
        player.swing(InteractionHand.MAIN_HAND);
        ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.THUNDER_STRIKE));
    }

    /** Right click with a scythe = uppercut (a shield in the off hand still blocks unless sneaking). */
    private static void handleUppercut(InputEvent.InteractionKeyMappingTriggered event, Minecraft minecraft,
                                       LocalPlayer player, CombatState state) {
        if (WeaponRules.hasShieldInOffhand(player) && !player.isShiftKeyDown()) {
            return;
        }
        if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK
                && isInteractiveBlock(minecraft, blockHit.getBlockPos())) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!com.betterpvp.combat.Uppercut.canUppercut(player, state, 0) || player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            return;
        }
        int cooldown = com.betterpvp.combat.Uppercut.cooldownTicks(player.getMainHandItem());
        state.uppercutReadyAt = player.level().getGameTime() + cooldown;
        player.getCooldowns().addCooldown(player.getMainHandItem(), cooldown);
        ModAnimations.play(player, WeaponAnimations.SCYTHE_UPPERCUT, ANIMATION_FADE_TICKS, UPPERCUT_FIRST_PERSON_TICKS);
        ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.UPPERCUT));
    }

    /**
     * Right click with a katana (Corte), a staff (Varredura) or the Katana Atômica (Corte duplo): a
     * shield in the off hand still blocks unless sneaking. Predicts the cooldown ({@code cooldown} 0 =
     * the server sets it) and the animation; true when the action was sent.
     */
    private static boolean handleSlashAction(InputEvent.InteractionKeyMappingTriggered event, Minecraft minecraft, LocalPlayer player,
                                             Action action, boolean ready, int cooldown, net.minecraft.resources.Identifier animation) {
        if (WeaponRules.hasShieldInOffhand(player) && !player.isShiftKeyDown()) {
            return false;
        }
        if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK
                && isInteractiveBlock(minecraft, blockHit.getBlockPos())) {
            return false;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!ready || player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            return false;
        }
        if (cooldown > 0) {
            player.getCooldowns().addCooldown(player.getMainHandItem(), cooldown);
        }
        ModAnimations.play(player, animation, ANIMATION_FADE_TICKS, UPPERCUT_FIRST_PERSON_TICKS);
        ClientPacketDistributor.sendToServer(new CombatActionPayload(action));
        return true;
    }

    /** Right click with a glove = Soco Pesado (a shield in the off hand still blocks unless sneaking). */
    private static void handleHeavyPunch(InputEvent.InteractionKeyMappingTriggered event, Minecraft minecraft,
                                         LocalPlayer player, CombatState state) {
        if (WeaponRules.hasShieldInOffhand(player) && !player.isShiftKeyDown()) {
            return;
        }
        if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK
                && isInteractiveBlock(minecraft, blockHit.getBlockPos())) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        // The item cooldown is the client's view of the Soco Pesado's cooldown: the server clears
        // it when Brigão blocks a hit.
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            return;
        }
        player.getCooldowns().addCooldown(player.getMainHandItem(), com.betterpvp.combat.HeavyPunch.cooldownTicks());
        ModAnimations.play(player, WeaponAnimations.GLOVE_HEAVY, ANIMATION_FADE_TICKS, HEAVY_PUNCH_FIRST_PERSON_TICKS);
        ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.HEAVY_PUNCH));
    }

    /** Right click with a sword = stab (unless it should open a door/chest, or block with a shield). */
    private static void handleUse(InputEvent.InteractionKeyMappingTriggered event, Minecraft minecraft,
                                  LocalPlayer player, CombatState state) {
        if (!WeaponRules.isSword(player.getMainHandItem())) {
            return;
        }
        if ((WeaponRules.hasShieldInOffhand(player) || WeaponRules.hasTridentInOffhand(player)) && !player.isShiftKeyDown()) {
            return; // let the shield block, or the off-hand trident be thrown (Gladiador)
        }
        if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK
                && isInteractiveBlock(minecraft, blockHit.getBlockPos())) {
            return; // doors, chests, buttons... keep working
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        // The sword's item cooldown is the client's stab cooldown: the server clears it after a
        // Guardiao counter-attack, which starts no cooldown.
        if (!WeaponRules.canStab(player, state, 0) || player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            return;
        }
        int cooldown = ServerConfig.STAB_COOLDOWN.getAsInt();
        player.getCooldowns().addCooldown(player.getMainHandItem(), cooldown);
        // No vanilla swing: the thrust animation is shown in first person too.
        ModAnimations.play(player, WeaponAnimations.STAB, ANIMATION_FADE_TICKS, STAB_FIRST_PERSON_TICKS);
        ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.STAB));
    }

    /** Dual wielding and Gêmeas: every other left click swings the off-hand weapon. */
    private static void handleAttack(InputEvent.InteractionKeyMappingTriggered event, Minecraft minecraft,
                                     LocalPlayer player, CombatState state) {
        if (WeaponRules.wearsGloves(player)) {
            // Gloves: every punch is the glove's (a normal attack); only the swinging arm alternates.
            if (state.nextHitOffhand) {
                event.setSwingHand(false);
                player.swing(InteractionHand.OFF_HAND);
            }
            state.nextHitOffhand = !state.nextHitOffhand;
            return;
        }
        if (!WeaponRules.alternatesHands(player)) {
            state.nextHitOffhand = false;
            return;
        }
        HitResult hit = minecraft.hitResult;
        boolean offhand = state.nextHitOffhand;
        if (hit instanceof EntityHitResult entityHit) {
            state.nextHitOffhand = !offhand;
            if (!offhand) {
                return; // vanilla main-hand attack
            }
            event.setCanceled(true);
            event.setSwingHand(false);
            Entity target = entityHit.getEntity();
            if (player.isWithinEntityInteractionRange(target, 0.0)) {
                ClientPacketDistributor.sendToServer(new OffhandAttackPayload(target.getId()));
            }
            player.resetAttackStrengthTicker();
            player.swing(InteractionHand.OFF_HAND);
        } else if (hit == null || hit.getType() == HitResult.Type.MISS) {
            // Swing at air: alternate the arm, vanilla handles the rest.
            state.nextHitOffhand = !offhand;
            if (offhand) {
                event.setSwingHand(false);
                player.swing(InteractionHand.OFF_HAND);
            }
        }
        // Mining blocks: untouched.
    }

    private static boolean isInteractiveBlock(Minecraft minecraft, BlockPos pos) {
        BlockState block = minecraft.level.getBlockState(pos);
        return block.getMenuProvider(minecraft.level, pos) != null
                || block.is(BlockTags.DOORS)
                || block.is(BlockTags.TRAPDOORS)
                || block.is(BlockTags.FENCE_GATES)
                || block.is(BlockTags.BUTTONS)
                || block.is(BlockTags.BEDS)
                || block.is(Blocks.LEVER);
    }

    // ------------------------------------------------------------------ heavy attack key

    /** Parry key: opens the parry window (the server decides; the client only predicts the animation). */
    private static void tickParry(Minecraft minecraft, LocalPlayer player) {
        while (ModKeyMappings.PARRY.consumeClick()) {
            if (minecraft.gui.screen() != null || !com.betterpvp.combat.ParryMechanics.isEnabled()
                    || com.betterpvp.client.finisher.FinisherClient.isLocalCinematic()) {
                continue;
            }
            com.betterpvp.combat.ParryData parry = com.betterpvp.combat.ParryMechanics.data(player);
            long now = player.level().getGameTime();
            if (parry.isReloading(now) || parry.isWindowOpen(now)) {
                continue;
            }
            ModAnimations.play(player, WeaponAnimations.PARRY, 1);
            ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.PARRY));
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        ModAnimations.tickLocalPlayer(player);
        tickParry(minecraft, player);
        CombatState state = player.getData(ModAttachments.COMBAT);
        boolean keyDown = ModKeyMappings.HEAVY_ATTACK.isDown() && minecraft.gui.screen() == null
                && !FinisherClient.isLocalCinematic();

        if (!state.heavyCharging) {
            if (keyDown && WeaponRules.canChargeHeavy(player)) {
                state.heavyCharging = true;
                state.heavyChargeTicks = 0;
                player.setSprinting(false);
                ModAnimations.play(player, WeaponAnimations.heavyCharge(player), CHARGE_FADE_TICKS);
                ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.HEAVY_START));
            }
            return;
        }

        if (!WeaponRules.canChargeHeavy(player)) {
            cancelCharge(player, state);
            return;
        }
        int fullCharge = WeaponRules.heavyChargeTicks(player);
        if (keyDown) {
            state.heavyChargeTicks++;
            player.setSprinting(false);
            if (state.heavyChargeTicks == fullCharge) {
                player.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 0.7F, 0.8F);
            }
            return;
        }

        // Key released: fire if charged enough, otherwise cancel.
        float charge = Math.min(1.0F, (float) state.heavyChargeTicks / fullCharge);
        state.heavyCharging = false;
        if (WeaponRules.heavyMultiplier(charge) > 0.0F) {
            // Lower the shield for the swing (sent before the release, so the server sees it in order).
            // Still holding right click raises it again a moment later.
            if (player.isUsingItem() && minecraft.gameMode != null) {
                minecraft.gameMode.releaseUsingItem(player);
            }
            player.swing(InteractionHand.MAIN_HAND);
            ModAnimations.play(player, WeaponAnimations.heavySwing(player), ANIMATION_FADE_TICKS);
            ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.HEAVY_RELEASE));
        } else {
            ModAnimations.stop(player);
            ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.HEAVY_CANCEL));
        }
    }

    private static void cancelCharge(LocalPlayer player, CombatState state) {
        state.heavyCharging = false;
        state.heavyChargeTicks = 0;
        ModAnimations.stop(player);
        ClientPacketDistributor.sendToServer(new CombatActionPayload(Action.HEAVY_CANCEL));
    }

    /** Local prediction of the attack speed / slowdown modifiers the server also applies. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            WeaponRules.updateAttributeModifiers(player, player.getData(ModAttachments.COMBAT).heavyCharging);
        }
    }

    /** Charge progress for the HUD, 0-1, or -1 when not charging. */
    public static float chargeProgress(LocalPlayer player, float partialTick) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (!state.heavyCharging || !ServerConfig.SPEC.isLoaded()) {
            return -1.0F;
        }
        return Math.min(1.0F, (state.heavyChargeTicks + partialTick) / WeaponRules.heavyChargeTicks(player));
    }

    private ClientCombat() {}
}
