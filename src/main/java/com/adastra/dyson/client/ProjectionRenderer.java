package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Renders the ghost projection of the selected multiblock structure.
 *
 * <p>While the player holds the projection tool (PROJECT mode) only the lowest unfinished layer is
 * shown, one layer at a time; while holding the creative structure placer (PLACE mode) the whole
 * structure is shown and can be placed with a double confirm.</p>
 */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ProjectionRenderer {
    private static final int GHOST_ALPHA = 120;
    private static final double MIN_DISTANCE = 1.5;
    private static BlockPos origin;
    private static Direction facing = Direction.NORTH;
    private static BlockPos lockedOrigin;

    private ProjectionRenderer() {
    }

    public static BlockPos origin() {
        return origin;
    }

    public static Direction facing() {
        return facing;
    }

    public static boolean isLocked() {
        return lockedOrigin != null;
    }

    public static void lock() {
        lockedOrigin = origin;
    }

    public static void unlock() {
        lockedOrigin = null;
    }

    private static boolean holds(LocalPlayer player, Item item) {
        return player.getMainHandItem().is(item) || player.getOffhandItem().is(item);
    }

    /** A ghost block currently under the crosshair (for HUD integrations such as Jade). */
    public record GhostHit(BlockPos pos, BlockState state, Vec3 location, Direction side) {
    }

    private static boolean holdsProjectionItem(LocalPlayer player) {
        boolean holdsTool = holds(player, ModRegistry.PROJECTION_TOOL.get());
        boolean holdsPlacer = holds(player, ModRegistry.CREATIVE_STRUCTURE_PLACER.get());
        return holdsTool && ProjectionState.mode() == ProjectionState.Mode.PROJECT
                || holdsPlacer && ProjectionState.mode() == ProjectionState.Mode.PLACE;
    }

    /**
     * Casts the player's view ray against the currently rendered ghost blocks and returns the
     * nearest one hit, or {@code null} when no ghost is shown or nothing ghostly is targeted.
     */
    public static GhostHit targetedGhost() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.screen != null) {
            return null;
        }
        MultiblockType selected = ProjectionState.selected();
        if (selected == null || origin == null || !holdsProjectionItem(player)) {
            return null;
        }
        List<MultiblockBlueprint.PlannedBlock> plan = MultiblockBlueprint.plan(selected, origin, facing);
        if (plan.isEmpty()) {
            return null;
        }
        boolean allLayers = ProjectionState.mode() == ProjectionState.Mode.PLACE;
        int currentLayer = Integer.MAX_VALUE;
        if (!allLayers) {
            for (MultiblockBlueprint.PlannedBlock block : plan) {
                if (block.layer() < currentLayer && mc.level.getBlockState(block.pos()).isAir()) {
                    currentLayer = block.layer();
                }
            }
            if (currentLayer == Integer.MAX_VALUE) {
                return null;
            }
        }
        Vec3 eye = player.getEyePosition(1.0F);
        double reach = Math.max(1.5, player.blockInteractionRange());
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(reach));
        GhostHit best = null;
        double bestDist = Double.MAX_VALUE;
        for (MultiblockBlueprint.PlannedBlock block : plan) {
            if (!allLayers && block.layer() != currentLayer) {
                continue;
            }
            if (!mc.level.getBlockState(block.pos()).isAir()) {
                continue;
            }
            VoxelShape shape = block.state().getShape(mc.level, block.pos());
            if (shape.isEmpty()) {
                shape = Shapes.block();
            }
            BlockHitResult hit = shape.clip(eye, end, block.pos());
            if (hit == null) {
                continue;
            }
            double dist = hit.getLocation().distanceToSqr(eye);
            if (dist < bestDist) {
                bestDist = dist;
                best = new GhostHit(block.pos(), block.state(), hit.getLocation(), hit.getDirection());
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            origin = null;
            return;
        }
        if (!holdsProjectionItem(mc.player) || ProjectionState.selected() == null) {
            origin = null;
            return;
        }
        if (lockedOrigin != null) {
            origin = lockedOrigin;
            return;
        }
        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == Type.BLOCK && hit instanceof BlockHitResult blockHit) {
            Vec3 look = mc.player.getLookAngle();
            Direction horizontal = Direction.getNearest(look.x, 0.0, look.z);
            if (horizontal != null && horizontal.getAxis().isHorizontal()) {
                facing = horizontal;
            }
            origin = blockHit.getBlockPos().relative(blockHit.getDirection());
        } else {
            origin = null;
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != Stage.AFTER_PARTICLES) {
            return;
        }
        MultiblockType selected = ProjectionState.selected();
        if (origin == null || selected == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        if (Vec3.atCenterOf(origin).distanceTo(mc.player.position()) < MIN_DISTANCE) {
            return;
        }
        List<MultiblockBlueprint.PlannedBlock> plan = MultiblockBlueprint.plan(selected, origin, facing);
        if (plan.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        boolean allLayers = ProjectionState.mode() == ProjectionState.Mode.PLACE;
        int done = 0;
        Map<Integer, Integer> remaining = new TreeMap<>();
        for (MultiblockBlueprint.PlannedBlock block : plan) {
            if (!mc.level.getBlockState(block.pos()).isAir()) {
                done++;
            } else {
                remaining.merge(block.layer(), 1, Integer::sum);
            }
        }
        int currentLayer = Integer.MAX_VALUE;
        if (!remaining.isEmpty()) {
            currentLayer = remaining.keySet().iterator().next();
        }

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        GhostBuffer ghosts = new GhostBuffer(mc.renderBuffers().bufferSource(), GHOST_ALPHA);
        for (MultiblockBlueprint.PlannedBlock block : plan) {
            if ((allLayers || block.layer() == currentLayer) && mc.level.getBlockState(block.pos()).isAir()) {
                pose.pushPose();
                pose.translate(block.pos().getX(), block.pos().getY(), block.pos().getZ());
                mc.getBlockRenderer().renderSingleBlock(block.state(), pose, ghosts,
                        15728880, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.translucent());
                pose.popPose();
            }
        }
        pose.popPose();
        mc.renderBuffers().bufferSource().endBatch(RenderType.translucent());

        if (isLocked()) {
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            VertexConsumer lines = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
            LevelRenderer.renderLineBox(pose, lines, new AABB(origin).inflate(0.01),
                    0.3F, 0.95F, 0.4F, 1.0F);
            pose.popPose();
            mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
        }

        Component keyName = ProjectionKeys.CONFIRM.getTranslatedKeyMessage();
        Component layer;
        if (allLayers) {
            layer = Component.translatable("message.ad_astra_dyson.projection.all_layers");
        } else if (remaining.isEmpty()) {
            layer = Component.translatable("message.ad_astra_dyson.projection.done");
        } else {
            layer = Component.translatable("message.ad_astra_dyson.projection.layer", currentLayer + 1, remaining.size());
        }
        mc.player.displayClientMessage(
                Component.translatable("message.ad_astra_dyson.projection.active",
                        Component.translatable(MultiblockBlueprint.nameKey(selected)),
                        done, plan.size(), layer,
                        Component.translatable("message.ad_astra_dyson.projection."
                                + (isLocked() ? "locked" : "following"), keyName)),
                true);
    }
}
