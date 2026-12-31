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
import net.minecraft.client.renderer.MultiBufferSource;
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

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * Renders the ghost projection of the selected multiblock structure.
 *
 * <p>While the player holds the projection tool (PROJECT mode) only the lowest unfinished layer is
 * shown, one layer at a time; while holding the creative structure placer (PLACE mode) the whole
 * structure is shown and can be placed with a double confirm.</p>
 *
 * <p>Performance: the blueprint scan (which blocks are already placed, which are still air, which
 * layer is current) used to run for every rendered frame and again for every Jade ray trace. It
 * now runs once per client tick into a {@link Scan} snapshot that both the renderer and
 * {@link #targetedGhost()} read, and the action-bar status line is only rebuilt when its content
 * actually changes instead of every frame.</p>
 */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ProjectionRenderer {
    private static final int GHOST_ALPHA = 120;
    private static final double MIN_DISTANCE = 1.5;
    /** The action-bar line fades after ~3 s, so it is refreshed every 2 s while nothing else changes. */
    private static final int MESSAGE_REFRESH_TICKS = 40;
    private static BlockPos origin;
    private static Direction facing = Direction.NORTH;
    private static BlockPos lockedOrigin;
    private static Scan scan;
    private static GhostBuffer ghostBuffer;
    private static long lastMessageKey = Long.MIN_VALUE;
    private static long lastMessageTick = Long.MIN_VALUE;

    private ProjectionRenderer() {
    }

    /** Snapshot of the blueprint state for the current selection/origin/facing, rebuilt once per tick. */
    private static final class Scan {
        final MultiblockType type;
        final BlockPos origin;
        final Direction facing;
        final boolean allLayers;
        final List<MultiblockBlueprint.PlannedBlock> plan;
        /** Ghost blocks to draw: the current unfinished layer, or every air block in PLACE mode. */
        final List<MultiblockBlueprint.PlannedBlock> ghosts;
        final int done;
        final int currentLayer;
        final int remainingLayers;

        Scan(MultiblockType type, BlockPos origin, Direction facing, boolean allLayers,
             List<MultiblockBlueprint.PlannedBlock> plan, List<MultiblockBlueprint.PlannedBlock> ghosts,
             int done, int currentLayer, int remainingLayers) {
            this.type = type;
            this.origin = origin;
            this.facing = facing;
            this.allLayers = allLayers;
            this.plan = plan;
            this.ghosts = ghosts;
            this.done = done;
            this.currentLayer = currentLayer;
            this.remainingLayers = remainingLayers;
        }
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

    private static boolean isStale(MultiblockType selected) {
        return scan == null
                || scan.type != selected
                || !origin.equals(scan.origin)
                || facing != scan.facing
                || scan.allLayers != (ProjectionState.mode() == ProjectionState.Mode.PLACE);
    }

    /** Returns the current snapshot, rebuilding it if the selection, origin, facing or mode changed. */
    private static Scan ensureScan(Minecraft mc, MultiblockType selected) {
        if (isStale(selected)) {
            refreshScan(mc, selected);
        }
        return scan;
    }

    /** One blueprint scan per client tick (or whenever the selection/origin/facing/mode changes). */
    private static void refreshScan(Minecraft mc, MultiblockType selected) {
        if (selected == null || origin == null || mc.level == null) {
            scan = null;
            return;
        }
        boolean allLayers = ProjectionState.mode() == ProjectionState.Mode.PLACE;
        List<MultiblockBlueprint.PlannedBlock> plan = MultiblockBlueprint.plan(selected, origin, facing);
        int done = 0;
        TreeMap<Integer, Integer> remaining = new TreeMap<>();
        List<MultiblockBlueprint.PlannedBlock> air = new ArrayList<>(plan.size());
        for (MultiblockBlueprint.PlannedBlock block : plan) {
            if (!mc.level.getBlockState(block.pos()).isAir()) {
                done++;
            } else {
                air.add(block);
                remaining.merge(block.layer(), 1, Integer::sum);
            }
        }
        int currentLayer = remaining.isEmpty() ? Integer.MAX_VALUE : remaining.firstKey();
        List<MultiblockBlueprint.PlannedBlock> ghosts;
        if (allLayers) {
            ghosts = air;
        } else if (currentLayer == Integer.MAX_VALUE) {
            ghosts = List.of();
        } else {
            List<MultiblockBlueprint.PlannedBlock> layer = new ArrayList<>();
            for (MultiblockBlueprint.PlannedBlock block : air) {
                if (block.layer() == currentLayer) {
                    layer.add(block);
                }
            }
            ghosts = layer;
        }
        scan = new Scan(selected, origin, facing, allLayers, plan, ghosts, done, currentLayer, remaining.size());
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
        Scan current = ensureScan(mc, selected);
        if (current == null || current.ghosts.isEmpty()) {
            return null;
        }
        Vec3 eye = player.getEyePosition(1.0F);
        double reach = Math.max(1.5, player.blockInteractionRange());
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(reach));
        GhostHit best = null;
        double bestDist = Double.MAX_VALUE;
        for (MultiblockBlueprint.PlannedBlock block : current.ghosts) {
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
            clear();
            return;
        }
        if (!holdsProjectionItem(mc.player) || ProjectionState.selected() == null) {
            clear();
            return;
        }
        if (lockedOrigin != null) {
            origin = lockedOrigin;
        } else {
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
        // One blueprint scan per tick; the renderer and the Jade ray trace reuse this snapshot.
        refreshScan(mc, ProjectionState.selected());
    }

    private static void clear() {
        origin = null;
        scan = null;
        lastMessageKey = Long.MIN_VALUE;
        lastMessageTick = Long.MIN_VALUE;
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
        Scan current = ensureScan(mc, selected);
        if (current == null || current.plan.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        if (!current.ghosts.isEmpty()) {
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            MultiBufferSource source = mc.renderBuffers().bufferSource();
            GhostBuffer ghosts = ghostBuffer(source);
            for (MultiblockBlueprint.PlannedBlock block : current.ghosts) {
                pose.pushPose();
                pose.translate(block.pos().getX(), block.pos().getY(), block.pos().getZ());
                mc.getBlockRenderer().renderSingleBlock(block.state(), pose, ghosts,
                        15728880, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.translucent());
                pose.popPose();
            }
            pose.popPose();
            mc.renderBuffers().bufferSource().endBatch(RenderType.translucent());
        }

        if (isLocked()) {
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            VertexConsumer lines = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
            LevelRenderer.renderLineBox(pose, lines, new AABB(origin).inflate(0.01),
                    0.3F, 0.95F, 0.4F, 1.0F);
            pose.popPose();
            mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
        }

        // The action-bar line only changes when progress or the lock state changes; rebuild and
        // resend it then (and once every 2 s so it does not fade) instead of every rendered frame.
        long messageKey = messageKey(current, isLocked());
        long now = mc.level.getGameTime();
        if (messageKey != lastMessageKey || now - lastMessageTick >= MESSAGE_REFRESH_TICKS) {
            lastMessageKey = messageKey;
            lastMessageTick = now;
            Component keyName = ProjectionKeys.CONFIRM.getTranslatedKeyMessage();
            Component layer;
            if (current.allLayers) {
                layer = Component.translatable("message.ad_astra_dyson.projection.all_layers");
            } else if (current.remainingLayers == 0) {
                layer = Component.translatable("message.ad_astra_dyson.projection.done");
            } else {
                layer = Component.translatable("message.ad_astra_dyson.projection.layer",
                        current.currentLayer + 1, current.remainingLayers);
            }
            mc.player.displayClientMessage(
                    Component.translatable("message.ad_astra_dyson.projection.active",
                            Component.translatable(MultiblockBlueprint.nameKey(selected)),
                            current.done, current.plan.size(), layer,
                            Component.translatable("message.ad_astra_dyson.projection."
                                    + (isLocked() ? "locked" : "following"), keyName)),
                    true);
        }
    }

    private static long messageKey(Scan current, boolean locked) {
        long key = current.type.ordinal();
        key = key * 31 + current.origin.asLong();
        key = key * 31 + current.facing.ordinal();
        key = key * 31 + (current.allLayers ? 1 : 0);
        key = key * 31 + (locked ? 1 : 0);
        key = key * 31 + current.done;
        key = key * 31 + current.plan.size();
        key = key * 31 + current.currentLayer;
        key = key * 31 + current.remainingLayers;
        return key;
    }

    /** Reuses one {@link GhostBuffer} as long as the underlying buffer source instance is unchanged. */
    private static GhostBuffer ghostBuffer(MultiBufferSource source) {
        if (ghostBuffer == null || ghostBuffer.delegate() != source) {
            ghostBuffer = new GhostBuffer(source, GHOST_ALPHA);
        }
        return ghostBuffer;
    }
}
