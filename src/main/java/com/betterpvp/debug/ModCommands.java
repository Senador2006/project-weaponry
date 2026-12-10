package com.betterpvp.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.betterpvp.BetterPvP;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.finisher.FinisherTimeline;
import com.betterpvp.finisher.FinisherType;
import com.betterpvp.item.GuideItem;
import com.betterpvp.registry.ModItems;
import com.betterpvp.trim.Karma;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The mod's command, {@code /projectweaponry} (v1.2.0, Etapa A):
 *
 * <ul>
 * <li>{@code /projectweaponry} alone lists its subcommands.</li>
 * <li>{@code /projectweaponry guide}: gives the Guia (anyone, no OP); not a second one if it's already in the
 * inventory; a full inventory drops it at the feet.</li>
 * <li>{@code /projectweaponry finisher <type> [distance]} (OP): spawns a weakened husk in front of the player
 * and plays that finisher on it right away (no combo needed). For iterating on the cutscenes.</li>
 * <li>{@code /projectweaponry killfeed <targets> [kills]} (OP, v1.3.1): gives players or training dummies
 * a karma (kills in the current period) to test the Custos Legis on, or shows theirs. A dummy shows its
 * kill feed above its head, and the verdict when judged.</li>
 * </ul>
 *
 * The old root {@code /betterpvp} still works in 1.2.0 (its {@code finisher}, OP only) and tells the
 * player the new name; it goes away in a later version.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ModCommands {
    public static final String ROOT = "projectweaponry";
    public static final String LEGACY_ROOT = "betterpvp";

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(ROOT)
                .executes(ModCommands::usage)
                .then(Commands.literal("guide").executes(ModCommands::guide))
                .then(finisher(false))
                .then(Commands.literal("killfeed")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ModCommands::killfeedShow)
                                .then(Commands.argument("kills", IntegerArgumentType.integer(0, 100000))
                                        .executes(ModCommands::killfeedSet)))));
        event.getDispatcher().register(Commands.literal(LEGACY_ROOT)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(ctx -> {
                    renamed(ctx.getSource());
                    return 0;
                })
                .then(finisher(true)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> finisher(boolean legacy) {
        LiteralArgumentBuilder<CommandSourceStack> finisher = Commands.literal("finisher")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        for (FinisherType type : FinisherType.values()) {
            finisher.then(Commands.literal(type.name().toLowerCase(Locale.ROOT))
                    .executes(ctx -> preview(ctx, type, defaultDistance(type), legacy))
                    .then(Commands.argument("distance", DoubleArgumentType.doubleArg(2.0, 48.0))
                            .executes(ctx -> preview(ctx, type, DoubleArgumentType.getDouble(ctx, "distance"), legacy))));
        }
        return finisher;
    }

    /** "/projectweaponry guide | finisher". */
    private static int usage(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.translatable("betterpvp.command.usage").withStyle(ChatFormatting.GOLD), false);
        ctx.getSource().sendSuccess(() -> Component.literal(" /" + ROOT + " guide").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" - ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable("betterpvp.command.guide.help").withStyle(ChatFormatting.GRAY)), false);
        ctx.getSource().sendSuccess(() -> Component.literal(" /" + ROOT + " finisher <type> [distance]").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" - ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable("betterpvp.command.finisher.help").withStyle(ChatFormatting.GRAY)), false);
        ctx.getSource().sendSuccess(() -> Component.literal(" /" + ROOT + " killfeed <targets> [kills]").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" - ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable("betterpvp.command.killfeed.help").withStyle(ChatFormatting.GRAY)), false);
        return 1;
    }

    private static void renamed(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable("betterpvp.command.renamed", "/" + ROOT).withStyle(ChatFormatting.YELLOW), false);
    }

    // ------------------------------------------------------------------ guide

    private static int guide(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return giveGuide(player) ? 1 : 0;
    }

    /** Gives {@code player} the Guia unless it already has one; returns whether it gave one. */
    public static boolean giveGuide(ServerPlayer player) {
        if (GuideItem.carries(player)) {
            player.sendSystemMessage(Component.translatable("betterpvp.command.guide.already").withStyle(ChatFormatting.GRAY));
            return false;
        }
        ItemStack guide = new ItemStack(ModItems.GUIDE.get());
        if (!player.getInventory().add(guide)) {
            // full inventory: at the feet, ready to be picked up by whoever asked for it
            ItemEntity entity = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), guide);
            entity.setNoPickUpDelay();
            entity.setTarget(player.getUUID());
            player.level().addFreshEntity(entity);
        }
        player.sendSystemMessage(Component.translatable("betterpvp.command.guide.given").withStyle(ChatFormatting.GOLD));
        return true;
    }

    // ------------------------------------------------------------------ kill feed (karma, v1.3.1)

    /** Players and training dummies among the targets: the ones the Custos Legis judges. */
    private static List<LivingEntity> judgeable(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<LivingEntity> targets = new ArrayList<>();
        for (Entity entity : EntityArgument.getEntities(ctx, "targets")) {
            if (entity instanceof Player || entity instanceof TrainingDummy) {
                targets.add((LivingEntity) entity);
            }
        }
        if (targets.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("betterpvp.command.killfeed.none"));
        }
        return targets;
    }

    /** "/projectweaponry killfeed <targets> <kills>": that karma in the current period (0 clears it). */
    private static int killfeedSet(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int kills = IntegerArgumentType.getInteger(ctx, "kills");
        List<LivingEntity> targets = judgeable(ctx);
        for (LivingEntity target : targets) {
            Karma.set(target, kills);
            if (target instanceof TrainingDummy dummy) {
                dummy.showLine(Component.translatable("betterpvp.dummy.killfeed", kills, Karma.weaknessLevel(kills))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        if (!targets.isEmpty()) {
            long reset = Karma.nextResetDay(ctx.getSource().getLevel());
            ctx.getSource().sendSuccess(() -> Component.translatable("betterpvp.command.killfeed.set", targets.size(), kills,
                    Karma.weaknessLevel(kills), reset).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        return targets.size();
    }

    /** "/projectweaponry killfeed <targets>": their karma now. */
    private static int killfeedShow(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        long reset = Karma.nextResetDay(ctx.getSource().getLevel());
        List<LivingEntity> targets = judgeable(ctx);
        for (LivingEntity target : targets) {
            int karma = Karma.get(target);
            ctx.getSource().sendSuccess(() -> Component.translatable("betterpvp.command.killfeed.show", target.getDisplayName(), karma,
                    Karma.weaknessLevel(karma), reset).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        }
        return targets.size();
    }

    // ------------------------------------------------------------------ finisher preview

    private static double defaultDistance(FinisherType type) {
        return type.ranged ? 12.0 : 3.0;
    }

    private static int preview(CommandContext<CommandSourceStack> ctx, FinisherType type, double distance, boolean legacy)
            throws CommandSyntaxException {
        if (legacy) {
            renamed(ctx.getSource());
        }
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        float yaw = player.getYRot();
        Vec3 forward = FinisherTimeline.forward(yaw);
        Vec3 spot = player.position().add(forward.scale(distance));
        Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        if (husk == null) {
            return 0;
        }
        husk.snapTo(spot.x, spot.y, spot.z, yaw + 180.0F, 0.0F);
        husk.setYHeadRot(yaw + 180.0F);
        husk.setYBodyRot(yaw + 180.0F);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        husk.setHealth(1.0F);
        // The CartPvP preview uses the "shot a TNT minecart" opening, with the cart beside the husk.
        Vec3 propOrigin = type == FinisherType.CART
                ? spot.add(new Vec3(-forward.z, 0.0, forward.x).scale(3.0)) : null;
        if (!FinisherManager.preview(player, husk, type, propOrigin)) {
            husk.discard();
            ctx.getSource().sendFailure(Component.literal("A finisher is already playing."));
            return 0;
        }
        return 1;
    }

    private ModCommands() {}
}
