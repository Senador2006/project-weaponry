package com.betterpvp.throwing;

import java.util.function.Consumer;

import com.betterpvp.combat.Gestures;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.gadget.Gadgets;
import com.betterpvp.registry.ModDataComponents;
import com.betterpvp.registry.ModEnchantments;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Kunai and shuriken (v1.2.0, Etapas B–D): thrown with the right button, one charge per throw
 * ({@link Charges}). At 0 the item stays in the slot and doesn't throw; picking a thrown one up gives
 * a charge back ({@link ThrownBlade}). Each has its own recharge, shown on the icon like the pearl's,
 * not the one the effect gadgets share, and neither counts for any combo.
 *
 * <p>The server makes the projectile and deals the damage; the client only asks for the throw (the
 * vanilla use packet) and shows the cooldown at once.
 */
public class ThrowingWeaponItem extends Item {
    /** Spread between the Aumentar copies, in degrees. */
    public static final float FAN_DEGREES = 8.0F;

    public enum Kind {
        /** Heavier and stronger: 5 charges, 3 damage, an arc like a snowball. Takes the Papel Explosivo. */
        KUNAI(5, 3.0F, 10, 1.8F, 0.03),
        /** Lighter, more of them: 10 charges, 2 damage, fast and flat. Takes the Aumentar. */
        SHURIKEN(10, 2.0F, 6, 2.4F, 0.01);

        public final int defaultCharges;
        public final float defaultDamage;
        public final int defaultCooldown;
        public final float speed;
        public final double gravity;

        Kind(int charges, float damage, int cooldown, float speed, double gravity) {
            this.defaultCharges = charges;
            this.defaultDamage = damage;
            this.defaultCooldown = cooldown;
            this.speed = speed;
            this.gravity = gravity;
        }

        public int maxCharges() {
            if (!ServerConfig.SPEC.isLoaded()) {
                return defaultCharges;
            }
            return (this == KUNAI ? ServerConfig.KUNAI_CHARGES : ServerConfig.SHURIKEN_CHARGES).getAsInt();
        }

        public float damage() {
            if (!ServerConfig.SPEC.isLoaded()) {
                return defaultDamage;
            }
            return (this == KUNAI ? ServerConfig.KUNAI_DAMAGE : ServerConfig.SHURIKEN_DAMAGE).get().floatValue();
        }

        public int cooldown() {
            if (!ServerConfig.SPEC.isLoaded()) {
                return defaultCooldown;
            }
            return (this == KUNAI ? ServerConfig.KUNAI_COOLDOWN : ServerConfig.SHURIKEN_COOLDOWN).getAsInt();
        }

        /** "Kunai" / "Shuriken" (the training dummy's note). */
        public Component displayName() {
            return Component.translatable("item.betterpvp." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private final Kind kind;

    public ThrowingWeaponItem(Kind kind, Item.Properties properties) {
        super(properties);
        this.kind = kind;
    }

    /** The registered properties: one per slot, full charges. The shuriken takes enchantments (only the Aumentar exists for it). */
    public static Item.Properties properties(Kind kind, Item.Properties properties) {
        properties = properties.stacksTo(1).component(ModDataComponents.CHARGES.get(), Charges.full(kind.defaultCharges));
        return kind == Kind.SHURIKEN ? properties.enchantable(1) : properties;
    }

    public Kind kind() {
        return kind;
    }

    public static boolean isThrowingWeapon(ItemStack stack) {
        return stack.getItem() instanceof ThrowingWeaponItem;
    }

    /** The stack's charges (full when the component is missing, e.g. from a command). */
    public static Charges charges(ItemStack stack) {
        if (!(stack.getItem() instanceof ThrowingWeaponItem weapon)) {
            return new Charges(0, 1);
        }
        Charges charges = stack.get(ModDataComponents.CHARGES.get());
        return charges != null ? charges : Charges.full(weapon.kind.maxCharges());
    }

    /** A stack of {@code item} with {@code current} charges. */
    public static ItemStack withCharges(ThrowingWeaponItem item, int current) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.CHARGES.get(), new Charges(current, item.kind.maxCharges()));
        return stack;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Gadgets.refuseIfDisabled(player)) {
            return InteractionResult.FAIL;
        }
        if (charges(stack).isEmpty() && !player.hasInfiniteMaterials()) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.throwing.empty", stack.getHoverName())
                        .withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel serverLevel) {
            throwFrom(serverLevel, player, stack);
        } else {
            startCooldown(player, stack);
        }
        Gestures.thrown(player, hand, kind == Kind.SHURIKEN ? WeaponAnimations.THROW_SIDE : WeaponAnimations.THROW_OVER);
        return InteractionResult.SUCCESS;
    }

    /** Server: throws one (plus the Aumentar copies), spends a charge and a paper throw, starts the recharge. */
    public void throwFrom(ServerLevel level, Player player, ItemStack stack) {
        boolean creative = player.hasInfiniteMaterials();
        ThrowPaper paper = stack.get(ModDataComponents.THROW_PAPER.get());
        Volley volley = new Volley();
        ThrownBlade main = new ThrownBlade(level, player, kind, paper, volley, false, creative);
        main.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, kind.speed, 0.5F);
        level.addFreshEntity(main);
        int copies = kind == Kind.SHURIKEN ? ModEnchantments.level(level, ModEnchantments.AUGMENT, stack) : 0;
        for (int i = 1; i <= copies; i++) {
            // the fan: +8°, -8°, +16°, -16°, +24°
            float offset = FAN_DEGREES * ((i + 1) / 2) * (i % 2 == 1 ? 1 : -1);
            ThrownBlade copy = new ThrownBlade(level, player, kind, null, volley, true, creative);
            copy.shootFromRotation(player, player.getXRot(), Mth.wrapDegrees(player.getYRot() + offset), 0.0F, kind.speed, 0.5F);
            level.addFreshEntity(copy);
        }
        if (!creative) {
            stack.set(ModDataComponents.CHARGES.get(), charges(stack).spend());
        }
        if (paper != null) {
            ThrowPaper left = paper.spend();
            if (left == null) {
                stack.remove(ModDataComponents.THROW_PAPER.get());
            } else {
                stack.set(ModDataComponents.THROW_PAPER.get(), left);
            }
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS,
                0.4F, (kind == Kind.SHURIKEN ? 1.8F : 1.4F) + level.getRandom().nextFloat() * 0.2F);
        startCooldown(player, stack);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    private void startCooldown(Player player, ItemStack stack) {
        int cooldown = kind.cooldown();
        if (cooldown > 0) {
            player.getCooldowns().addCooldown(stack, cooldown);
        }
    }

    /** Keeps the maximum in step with the server config. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        Charges charges = stack.get(ModDataComponents.CHARGES.get());
        int max = kind.maxCharges();
        if (charges == null) {
            stack.set(ModDataComponents.CHARGES.get(), Charges.full(max));
        } else if (charges.max() != max) {
            stack.set(ModDataComponents.CHARGES.get(), charges.withMax(max));
        }
    }

    // ------------------------------------------------------------------ the bar follows the charges

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !charges(stack).isFull();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        Charges charges = charges(stack);
        return Math.round(13.0F * charges.current() / charges.max());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFFB8C4D6;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        Charges charges = charges(stack);
        builder.accept(Component.translatable("betterpvp.throwing.charges", charges.current(), charges.max())
                .withStyle(charges.isEmpty() ? ChatFormatting.RED : ChatFormatting.GRAY));
        ThrowPaper paper = stack.get(ModDataComponents.THROW_PAPER.get());
        if (paper != null) {
            builder.accept(Component.translatable("betterpvp.paper.on_item", paper.kind().displayName(), paper.throwsLeft())
                    .withStyle(paper.kind().color));
        }
        builder.accept(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.DARK_GRAY));
    }
}
