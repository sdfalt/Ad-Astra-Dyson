package com.adastra.dyson.gametest;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.entity.PayloadModuleEntity;
import com.adastra.dyson.entity.TurntableCollisionEntity;
import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.PayloadModules;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * World-level GameTests (run with {@code ./gradlew runGameTestServer --offline} with the Ad Astra
 * prerequisites in {@code run/gametest/mods}). They build a real 7x7x1 maglev turntable from the
 * blueprint on the {@code gametest_platform} template and exercise the server-side behaviour that
 * the pure self tests cannot reach: structure formation, disc/belt height alignment, the disc
 * collision slab spawn/removal, payload routing across the disc onto the output belt, the legacy
 * (base-layer) belt warning, and payload re-seating after the controller is broken.
 */
@GameTestHolder(AdAstraDyson.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DysonGameTests {
    /** Turntable controller cell in template-relative coordinates (base layer y=2, facing NORTH). */
    private static final BlockPos CONTROLLER = new BlockPos(5, 2, 8);
    /** Disc centre in template-relative coordinates (3 blocks north of the controller, rail layer y=3). */
    private static final BlockPos CENTER = new BlockPos(5, 3, 5);

    private static BlockState belt(Direction facing) {
        return ModRegistry.HEAVY_LOAD_TRACK_STRAIGHT.get().defaultBlockState().setValue(HeavyRailBlock.FACING, facing);
    }

    private static void buildTurntable(GameTestHelper helper) {
        // plan() is pure offset arithmetic: passing the relative controller cell yields relative positions.
        for (MultiblockBlueprint.PlannedBlock planned
                : MultiblockBlueprint.plan(MultiblockType.MAGLEV_TURNTABLE, CONTROLLER, Direction.NORTH)) {
            helper.setBlock(planned.pos(), planned.state());
        }
    }

    private static ControllerBlockEntity formedTurntable(GameTestHelper helper, BlockPos worldController) {
        if (helper.getLevel().getBlockEntity(worldController) instanceof ControllerBlockEntity controller) {
            if (controller.isFormed()) {
                return controller;
            }
            helper.fail("turntable controller at " + worldController + " did not form: "
                    + controller.status().toComponent().getString());
            return null;
        }
        helper.fail("no controller block entity at " + worldController + ", block="
                + helper.getLevel().getBlockState(worldController));
        return null;
    }

    private static List<TurntableCollisionEntity> slabsAround(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(TurntableCollisionEntity.class,
                new AABB(center.getX() - 4, center.getY() - 1, center.getZ() - 4,
                        center.getX() + 5, center.getY() + 3, center.getZ() + 5));
    }

    /** Formation, disc/belt height alignment, collision slab, output-side status and update-tag sync. */
    @GameTest(template = "gametest_platform", timeoutTicks = 200)
    public void turntableFormsWithCollisionAndAlignedHeight(GameTestHelper helper) {
        buildTurntable(helper);
        // Belt on the default output side (front/NORTH outer row) pointing INTO the disc.
        helper.setBlock(new BlockPos(5, 3, 1), belt(Direction.SOUTH));
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(CONTROLLER);
            ControllerBlockEntity controller = formedTurntable(helper, controllerPos);
            helper.assertTrue(controller.type().kind == MultiblockType.Kind.TURNTABLE, "controller kind must be TURNTABLE");
            helper.assertTrue(TurntableRouting.turntableRailY(controller) == controllerPos.getY() + 1,
                    "rail layer must be one block above the controller");
            // Output side status: only an inward-pointing belt on the output side -> 1.
            helper.assertTrue(TurntableRouting.outputSideStatus(level, controller) == 1,
                    "inward-only output belt should report status 1");
            // Disc surface and belt surface must be at exactly the same height.
            Vec3 discSurface = PayloadRouting.nodeSurface(level, controllerPos);
            Vec3 beltSurface = PayloadRouting.nodeSurface(level, helper.absolutePos(new BlockPos(5, 3, 1)));
            helper.assertTrue(Math.abs(discSurface.y - beltSurface.y) < 1e-6,
                    "disc surface " + discSurface.y + " must equal belt surface " + beltSurface.y);
            // Exactly one invisible collision slab exists for the disc.
            List<TurntableCollisionEntity> slabs = slabsAround(level, controller.turntableCenter());
            helper.assertTrue(slabs.size() == 1, "expected exactly one turntable collision slab, got " + slabs.size());
            // Client sync tag carries the formed flag and turntable sides.
            controller.setTurntableInputSide(1);
            var tag = controller.getUpdateTag(level.registryAccess());
            helper.assertTrue(tag.getBoolean("Formed"), "update tag must carry Formed");
            helper.assertTrue(tag.getInt("TurntableInput") == 1, "update tag must carry TurntableInput");
            helper.succeed();
        });
    }

    /** A payload rides from an input belt across the disc and leaves onto the output belt. */
    @GameTest(template = "gametest_platform", timeoutTicks = 300)
    public void payloadRidesFromInputBeltToOutputBelt(GameTestHelper helper) {
        buildTurntable(helper);
        // East side belt pointing WEST into the disc (input side is adopted automatically).
        helper.setBlock(new BlockPos(9, 3, 5), belt(Direction.WEST));
        // Front (default output side) belt pointing NORTH away from the disc.
        helper.setBlock(new BlockPos(5, 3, 1), belt(Direction.NORTH));
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(CONTROLLER);
            ControllerBlockEntity controller = formedTurntable(helper, controllerPos);
            helper.assertTrue(TurntableRouting.outputSideStatus(level, controller) == 0,
                    "outward output belt should report status 0");
            PayloadModuleEntity payload = PayloadRouting.spawnOnNode(level,
                    helper.absolutePos(new BlockPos(9, 3, 5)), PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(payload != null, "payload should spawn on the input belt");
            helper.runAfterDelay(160, () -> {
                BlockPos outputBelt = helper.absolutePos(new BlockPos(5, 3, 1));
                helper.assertTrue(!payload.isRemoved(), "payload should still exist on the output belt");
                helper.assertTrue(outputBelt.equals(payload.currentNode()),
                        "payload should leave the disc onto the output belt " + outputBelt
                                + ", but is at " + payload.currentNode());
                helper.succeed();
            });
        });
    }

    /** A belt left on the old placement layer (controller/base layer) is flagged and does not feed the disc. */
    @GameTest(template = "gametest_platform", timeoutTicks = 200)
    public void legacyLayerBeltIsDetectedButDoesNotFeed(GameTestHelper helper) {
        buildTurntable(helper);
        // Old placement: belt on the base layer (y=1) at the front outer row, pointing toward the old footprint.
        helper.setBlock(new BlockPos(5, 2, 1), belt(Direction.SOUTH));
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(CONTROLLER);
            ControllerBlockEntity controller = formedTurntable(helper, controllerPos);
            BlockPos legacyBelt = helper.absolutePos(new BlockPos(5, 2, 1));
            helper.assertTrue(TurntableRouting.legacyBeltsOnControllerLayer(level, controller),
                    "legacy belt on the base layer must be detected");
            helper.assertTrue(TurntableRouting.entrySide(controller, legacyBelt) == -1,
                    "legacy layer belt must not count as an entry rail");
            helper.assertTrue(TurntableRouting.turntableAtDifferentY(level, legacyBelt) == controller,
                    "different-layer hint must find the turntable above the legacy belt");
            helper.succeed();
        });
    }

    /** Breaking the controller removes the collision slab and re-seats a payload on the disc onto the belt 4 blocks away. */
    @GameTest(template = "gametest_platform", timeoutTicks = 200)
    public void brokenTurntableReseatsPayloadAndRemovesCollision(GameTestHelper helper) {
        buildTurntable(helper);
        helper.setBlock(new BlockPos(5, 3, 1), belt(Direction.NORTH));
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(CONTROLLER);
            ControllerBlockEntity controller = formedTurntable(helper, controllerPos);
            BlockPos center = controller.turntableCenter();
            PayloadModuleEntity payload = PayloadRouting.spawnOnNode(level, controllerPos,
                    PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(payload != null, "payload should spawn on the disc centre");
            helper.assertTrue(slabsAround(level, center).size() == 1, "collision slab should exist before breaking");
            // Remove the controller block: the structure is broken and the block entity is removed.
            helper.setBlock(CONTROLLER, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(45, () -> {
                BlockPos outputBelt = helper.absolutePos(new BlockPos(5, 3, 1));
                helper.assertTrue(outputBelt.equals(payload.currentNode()),
                        "payload on a broken turntable should re-seat onto the belt 4 blocks away, but is at "
                                + payload.currentNode());
                helper.assertTrue(slabsAround(level, center).isEmpty(),
                        "collision slab must be removed after the controller is broken, left "
                                + slabsAround(level, center).size());
                helper.succeed();
            });
        });
    }
}
