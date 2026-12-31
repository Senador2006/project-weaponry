package com.betterpvp.client.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.betterpvp.BetterPvP;
import com.betterpvp.altar.AltarBlock;
import com.betterpvp.altar.AltarCeremony;
import com.betterpvp.network.AltarCeremonyPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * The altars, seen (v1.4.0). Offerings resting on one float and circle over its basin instead of lying
 * there (only drawn there: the item entities stay where they fell). A ritual ({@link AltarCeremonyPayload})
 * draws the offerings in a tightening spiral around the catalyst, which spins faster and faster until
 * the lightning turns it into the legendary weapon.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class AltarRenderer {
    // ------------------------------------------------------------------ offerings waiting

    private static final float ORBIT_RADIUS = 0.42F;
    private static final float ORBIT_HEIGHT = 0.3F;
    /** Ticks for an item that lands on the altar to rise to its orbit. */
    private static final float RISE_TICKS = 14.0F;

    /** How far each item on an altar has risen (0 to 1), and when that was worked out. */
    private static final class Rise {
        float amount;
        float at;
    }

    private static final Map<ItemEntity, Rise> RISING = new WeakHashMap<>();

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.<ItemEntity, ItemEntityRenderState>registerEntityModifier(ItemEntityRenderer.class, AltarRenderer::modify);
    }

    private static void modify(ItemEntity entity, ItemEntityRenderState state) {
        for (Show show : SHOWS) {
            if (show.payload.result() == entity.getId()) {
                state.item.clear(); // the show draws it
                return;
            }
        }
        BlockPos below = BlockPos.containing(entity.getX(), entity.getY() - 0.1, entity.getZ());
        boolean onAltar = entity.onGround() && entity.level().getBlockState(below).getBlock() instanceof AltarBlock;
        Rise rise = RISING.get(entity);
        if (rise == null) {
            if (!onAltar) {
                return;
            }
            rise = new Rise();
            rise.at = state.ageInTicks;
            RISING.put(entity, rise);
        }
        float passed = Mth.clamp(state.ageInTicks - rise.at, 0.0F, 5.0F);
        rise.at = state.ageInTicks;
        rise.amount = Mth.approach(rise.amount, onAltar ? 1.0F : 0.0F, passed / RISE_TICKS);
        if (rise.amount <= 0.0F || !onAltar) {
            return; // picked up or pushed off: it's back to an item on the ground
        }
        float eased = rise.amount * rise.amount * (3.0F - 2.0F * rise.amount);
        // the golden angle spreads any number of them around; the level's clock keeps them all turning together
        float angle = entity.getId() * 2.39996F + (entity.level().getGameTime() % 24000L + state.partialTick) * 0.045F;
        state.x = Mth.lerp(eased, state.x, below.getX() + 0.5 + Mth.cos(angle) * ORBIT_RADIUS);
        state.z = Mth.lerp(eased, state.z, below.getZ() + 0.5 + Mth.sin(angle) * ORBIT_RADIUS);
        state.y += eased * (ORBIT_HEIGHT + 0.06F * Mth.sin(angle * 2.0F + entity.getId()));
    }

    // ------------------------------------------------------------------ the ceremony

    /** The offerings start their spiral one after the other over this share of the time to the strike. */
    private static final float STAGGER = 0.3F;
    private static final float SPIRAL_RADIUS = 1.15F;
    /** How long the legendary weapon is over the altar, in blocks. */
    private static final float RESULT_SIZE = 1.5F;
    private static final double VISIBLE_DISTANCE = 64.0;

    private static final class Show {
        final AltarCeremonyPayload payload;
        final int strike;
        int age;

        Show(AltarCeremonyPayload payload) {
            this.payload = payload;
            this.strike = AltarCeremony.strikeTick(payload.ticks());
        }

        Vec3 center() {
            return Vec3.atBottomCenterOf(payload.pos()).add(0.0, AltarCeremony.HEIGHT, 0.0);
        }

        /** How far offering {@code i} is on its way in: below 0 not yet, 1 gone. */
        float progress(int i, float time) {
            int count = payload.offerings().size();
            float start = count < 2 ? 0.0F : STAGGER * strike * i / (count - 1);
            return (time - start) / (strike * (1.0F - STAGGER));
        }

        Vec3 offering(int i, float time) {
            float x = Mth.clamp(progress(i, time), 0.0F, 1.0F);
            double angle = i * Math.PI * 2.0 / payload.offerings().size() + time * 0.06 + x * x * 9.0;
            double radius = SPIRAL_RADIUS * (1.0 - x * x * x) * Mth.clamp(time / 8.0F, 0.4F, 1.0F);
            double height = Mth.lerp(x, -0.6, 0.0) + 0.35 * Math.sin(x * Math.PI);
            return center().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
        }
    }

    private static final List<Show> SHOWS = new ArrayList<>();

    public static void start(AltarCeremonyPayload payload) {
        SHOWS.removeIf(show -> show.payload.pos().equals(payload.pos()));
        SHOWS.add(new Show(payload));
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            SHOWS.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        for (Iterator<Show> it = SHOWS.iterator(); it.hasNext(); ) {
            Show show = it.next();
            show.age++;
            // one tick early: whoever takes it takes the item entity, which has to be drawn by then
            if (show.age >= show.payload.ticks() - 1 || !(minecraft.level.getBlockState(show.payload.pos()).getBlock() instanceof AltarBlock altar)) {
                it.remove();
            } else {
                particles(minecraft.level, show, altar.kind().particle());
            }
        }
    }

    private static void particles(ClientLevel level, Show show, ParticleOptions particle) {
        Vec3 center = show.center();
        for (int i = 0; i < show.payload.offerings().size(); i++) {
            float now = show.progress(i, show.age);
            if (now > 0.0F && now < 1.0F && (show.age + i) % 2 == 0) {
                Vec3 at = show.offering(i, show.age);
                Vec3 in = center.subtract(at).scale(0.06);
                level.addParticle(particle, at.x, at.y, at.z, in.x, in.y, in.z);
            } else if (now >= 1.0F && show.progress(i, show.age - 1) < 1.0F) { // swallowed
                for (int j = 0; j < 6; j++) {
                    level.addParticle(ParticleTypes.ENCHANT, center.x, center.y + 0.2, center.z, level.getRandom().nextGaussian() * 0.7,
                            level.getRandom().nextGaussian() * 0.7, level.getRandom().nextGaussian() * 0.7);
                }
                level.playLocalSound(center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2F,
                        0.7F + 0.8F * i / show.payload.offerings().size(), false);
            }
        }
        if (show.age == show.strike) {
            for (int j = 0; j < 24; j++) {
                level.addParticle(particle, center.x, center.y, center.z, level.getRandom().nextGaussian() * 0.12,
                        level.getRandom().nextGaussian() * 0.12, level.getRandom().nextGaussian() * 0.12);
            }
        } else if (show.age > show.strike && show.age % 2 == 0) {
            double angle = show.age * 0.7;
            level.addParticle(particle, center.x + Math.cos(angle) * 0.6, center.y - 0.4, center.z + Math.sin(angle) * 0.6, 0.0, 0.04, 0.0);
        }
    }

    // ------------------------------------------------------------------ drawing

    /** One item in the air, for one frame: where its middle is, how it's turned, its size and light. */
    private record Drawn(ItemStackRenderState item, Vec3 at, float yaw, float scale, int light) {}

    private static final ContextKey<List<Drawn>> DRAWN = new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "altar_ceremony"));

    @SubscribeEvent
    static void onExtract(ExtractLevelRenderStateEvent event) {
        if (SHOWS.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = event.getLevel();
        Vec3 camera = event.getCamera().position();
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        List<Drawn> drawn = new ArrayList<>();
        for (Show show : SHOWS) {
            Vec3 center = show.center();
            if (center.distanceToSqr(camera) > VISIBLE_DISTANCE * VISIBLE_DISTANCE) {
                continue;
            }
            float time = show.age + partial;
            int light = LightCoordsUtil.pack(Math.max(10, level.getBrightness(LightLayer.BLOCK, BlockPos.containing(center))),
                    level.getBrightness(LightLayer.SKY, BlockPos.containing(center)));
            List<ItemStack> offerings = show.payload.offerings();
            for (int i = 0; i < offerings.size(); i++) {
                float x = show.progress(i, time);
                if (x < 1.0F) {
                    float in = Math.max(0.0F, x);
                    drawn.add(new Drawn(resolve(minecraft, level, offerings.get(i)), show.offering(i, time), time * 6.0F + i * 40.0F,
                            1.0F - 0.75F * in * in * in, light));
                }
            }
            if (time < show.strike) {
                float x = time / show.strike;
                // out of the hand and over the altar, then spinning up and shaking
                float rise = 1.0F - Mth.square(1.0F - Math.min(1.0F, time / 9.0F));
                Vec3 from = hand(level, show, partial, center);
                Vec3 at = from.lerp(center, rise).add(Math.sin(time * 2.9) * 0.05 * x * x, Math.sin(time * 0.2) * 0.04, Math.cos(time * 3.3) * 0.05 * x * x);
                drawn.add(new Drawn(resolve(minecraft, level, show.payload.catalyst()), at, time * 5.0F + x * x * x * 900.0F, 1.0F + 0.5F * rise, light));
            } else if (level.getEntity(show.payload.result()) instanceof ItemEntity result) {
                float x = (time - show.strike) / Math.max(1, show.payload.ticks() - show.strike);
                float pop = 1.0F + 1.4F * (float) Math.exp(-x * 9.0F); // big in the flash, settling
                ItemStackRenderState item = resolve(minecraft, level, result.getItem());
                float leave = Mth.clamp((x - 0.75F) / 0.25F, 0.0F, 1.0F); // and down to an item's size when it goes
                drawn.add(new Drawn(item, center.add(0.0, 0.1 * Math.sin(x * Math.PI), 0.0),
                        200.0F * (1.0F - Mth.square(1.0F - x)), Mth.lerp(leave, RESULT_SIZE / size(item) * pop, 1.0F), LightCoordsUtil.FULL_BRIGHT));
            }
        }
        if (!drawn.isEmpty()) {
            event.getRenderState().setRenderData(DRAWN, drawn);
        }
    }

    private static ItemStackRenderState resolve(Minecraft minecraft, ClientLevel level, ItemStack stack) {
        ItemStackRenderState item = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.GROUND, level, null, 0);
        return item;
    }

    /** The longest side of the item as drawn on the ground, in blocks (the legendary models are far bigger than a sprite). */
    private static float size(ItemStackRenderState item) {
        AABB bounds = item.getModelBoundingBox();
        return (float) Math.max(0.1, Math.max(bounds.getYsize(), Math.max(bounds.getXsize(), bounds.getZsize())));
    }

    /** About where the maker's hand is. */
    private static Vec3 hand(ClientLevel level, Show show, float partial, Vec3 center) {
        Entity maker = level.getEntity(show.payload.maker());
        if (maker == null) {
            return center;
        }
        Vec3 look = Vec3.directionFromRotation(0.0F, maker.getYRot(partial));
        return maker.getPosition(partial).add(look.x * 0.5 - look.z * 0.35, 1.0, look.z * 0.5 + look.x * 0.35);
    }

    @SubscribeEvent
    static void onSubmit(SubmitCustomGeometryEvent event) {
        List<Drawn> drawn = event.getLevelRenderState().getRenderData(DRAWN);
        if (drawn == null) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poses = event.getPoseStack();
        for (Drawn one : drawn) {
            AABB bounds = one.item.getModelBoundingBox();
            poses.pushPose();
            poses.translate(one.at.x - camera.x, one.at.y - camera.y, one.at.z - camera.z);
            poses.mulPose(Axis.YP.rotationDegrees(one.yaw));
            poses.scale(one.scale, one.scale, one.scale);
            poses.translate(-bounds.getCenter().x, -bounds.getCenter().y, -bounds.getCenter().z);
            one.item.submit(poses, event.getSubmitNodeCollector(), one.light, OverlayTexture.NO_OVERLAY, 0);
            poses.popPose();
        }
    }

    private AltarRenderer() {}
}
