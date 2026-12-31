package itprojection.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import itprojection.ITProjection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.model.data.ModelData;

@EventBusSubscriber(modid = ITProjection.MODID, value = Dist.CLIENT)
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

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            boolean holdsProjector = mc.player.getMainHandItem().is(ITProjection.PROJECTION_TOOL.get())
                    || mc.player.getOffhandItem().is(ITProjection.PROJECTION_TOOL.get());
            boolean holdsPlacer = mc.player.getMainHandItem().is(ITProjection.CREATIVE_STRUCTURE_PLACER.get())
                    || mc.player.getOffhandItem().is(ITProjection.CREATIVE_STRUCTURE_PLACER.get());
            boolean toolMatchesMode = holdsProjector && ProjectionState.mode() == ProjectionState.Mode.PROJECT
                    || holdsPlacer && ProjectionState.mode() == ProjectionState.Mode.PLACE;
            if (!toolMatchesMode || ProjectionState.selected() == null) {
                origin = null;
            } else if (lockedOrigin != null) {
                origin = lockedOrigin;
            } else {
                HitResult hit = mc.hitResult;
                if (hit != null && hit.getType() == Type.BLOCK) {
                    facing = ProjectionState.facingFrom(mc.player.getLookAngle());
                    origin = ProjectionState.anchor(hit, facing);
                } else {
                    origin = null;
                }
            }
        } else {
            origin = null;
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES) {
            if (origin != null && ProjectionState.selected() != null) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null && mc.player != null) {
                    if (!(Vec3.atCenterOf(origin).distanceTo(mc.player.position()) < MIN_DISTANCE)) {
                        List<ProjectionState.PlannedBlock> plan = ProjectionState.plan(mc.level, origin, facing);
                        if (!plan.isEmpty()) {
                            Vec3 camera = event.getCamera().getPosition();
                            PoseStack pose = event.getPoseStack();
                            boolean allLayers = ProjectionState.mode() == ProjectionState.Mode.PLACE;
                            int done = 0;
                            Map<Integer, Integer> remaining = new TreeMap<>();

                            for (ProjectionState.PlannedBlock block : plan) {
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

                            for (ProjectionState.PlannedBlock block : plan) {
                                if ((allLayers || block.layer() == currentLayer)
                                        && mc.level.getBlockState(block.pos()).isAir()) {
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
                                layer = Component.translatable("desc.itprojection.info.projection.allLayers");
                            } else if (remaining.isEmpty()) {
                                layer = Component.translatable("desc.itprojection.info.projection.done");
                            } else {
                                layer = Component.translatable("desc.itprojection.info.projection.layer",
                                        currentLayer + 1, remaining.size());
                            }

                            mc.player.displayClientMessage(
                                    Component.translatable("desc.itprojection.info.projection.active",
                                            ProjectionState.selectedName(), done, plan.size(), layer,
                                            Component.translatable(
                                                    "desc.itprojection.info."
                                                            + (isLocked() ? "projection.locked" : "projection.following"),
                                                    keyName)),
                                    true);
                        }
                    }
                }
            }
        }
    }
}
