package com.betterpvp.debug;

import java.util.Locale;

import com.betterpvp.BetterPvP;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.finisher.FinisherTimeline;
import com.betterpvp.finisher.FinisherType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /betterpvp finisher <type> [distance] [player]}: spawns a weakened husk in front of the
 * player and plays that finisher on it right away (no combo needed). With {@code player} the victim
 * is a mannequin, which has a player's body and so shows the hit reactions. For iterating on the
 * cutscenes.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class FinisherPreviewCommand {
    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> finisher = Commands.literal("finisher");
        for (FinisherType type : FinisherType.values()) {
            finisher.then(Commands.literal(type.name().toLowerCase(Locale.ROOT))
                    .executes(ctx -> run(ctx, type, defaultDistance(type), EntityTypes.HUSK))
                    .then(Commands.literal("player").executes(ctx -> run(ctx, type, defaultDistance(type), EntityTypes.MANNEQUIN)))
                    .then(Commands.argument("distance", DoubleArgumentType.doubleArg(2.0, 48.0))
                            .executes(ctx -> run(ctx, type, DoubleArgumentType.getDouble(ctx, "distance"), EntityTypes.HUSK))
                            .then(Commands.literal("player").executes(ctx ->
                                    run(ctx, type, DoubleArgumentType.getDouble(ctx, "distance"), EntityTypes.MANNEQUIN)))));
        }
        event.getDispatcher().register(Commands.literal("betterpvp")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(finisher));
    }

    private static double defaultDistance(FinisherType type) {
        return type.ranged ? 12.0 : 3.0;
    }

    private static int run(CommandContext<CommandSourceStack> ctx, FinisherType type, double distance,
            EntityType<? extends LivingEntity> victimType) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        float yaw = player.getYRot();
        Vec3 forward = FinisherTimeline.forward(yaw);
        Vec3 spot = player.position().add(forward.scale(distance));
        LivingEntity victim = victimType.create(level, EntitySpawnReason.COMMAND);
        if (victim == null) {
            return 0;
        }
        victim.snapTo(spot.x, spot.y, spot.z, yaw + 180.0F, 0.0F);
        victim.setYHeadRot(yaw + 180.0F);
        victim.setYBodyRot(yaw + 180.0F);
        if (victim instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        level.addFreshEntity(victim);
        victim.setHealth(1.0F);
        // The CartPvP preview uses the "shot a TNT minecart" opening, with the cart beside the husk.
        Vec3 propOrigin = type == FinisherType.CART
                ? spot.add(new Vec3(-forward.z, 0.0, forward.x).scale(3.0)) : null;
        if (!FinisherManager.preview(player, victim, type, propOrigin)) {
            victim.discard();
            ctx.getSource().sendFailure(Component.literal("A finisher is already playing."));
            return 0;
        }
        return 1;
    }

    private FinisherPreviewCommand() {}
}
