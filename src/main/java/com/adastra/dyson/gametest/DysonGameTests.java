package com.adastra.dyson.gametest;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.EnergyPipeBlock;
import com.adastra.dyson.Config;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.entity.PayloadModuleEntity;
import com.adastra.dyson.entity.TurntableCollisionEntity;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.PayloadModules;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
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
        buildStructure(helper, MultiblockType.MAGLEV_TURNTABLE, CONTROLLER);
    }

    private static void buildStructure(GameTestHelper helper, MultiblockType type, BlockPos relativeController) {
        // plan() is pure offset arithmetic: passing the relative controller cell yields relative positions.
        for (MultiblockBlueprint.PlannedBlock planned
                : MultiblockBlueprint.plan(type, relativeController, Direction.NORTH)) {
            helper.setBlock(planned.pos(), planned.state());
        }
    }

    private static ControllerBlockEntity formedController(GameTestHelper helper, BlockPos worldController,
                                                          MultiblockType.Kind expectedKind) {
        if (helper.getLevel().getBlockEntity(worldController) instanceof ControllerBlockEntity controller) {
            if (controller.isFormed()) {
                helper.assertTrue(controller.type().kind == expectedKind,
                        "controller kind must be " + expectedKind + ", got " + controller.type().kind);
                return controller;
            }
            helper.fail("controller at " + worldController + " did not form: "
                    + controller.status().toComponent().getString());
            return null;
        }
        helper.fail("no controller block entity at " + worldController + ", block="
                + helper.getLevel().getBlockState(worldController));
        return null;
    }

    private static void fillFuelTowerInputs(GameTestHelper helper, ServerLevel level, BlockPos worldController) {
        // Canonical fixed slots for the fuel tower: fluid inputs at (-1,0,0)/(1,0,0), item input (0,1,0),
        // energy input (0,2,0), fluid output (0,3,0), facing NORTH -> right = EAST.
        HatchBlockEntity hydrogen = level.getBlockEntity(worldController.offset(-1, 0, 0)) instanceof HatchBlockEntity h ? h : null;
        HatchBlockEntity oxygen = level.getBlockEntity(worldController.offset(1, 0, 0)) instanceof HatchBlockEntity h ? h : null;
        HatchBlockEntity items = level.getBlockEntity(worldController.offset(0, 1, 0)) instanceof HatchBlockEntity h ? h : null;
        HatchBlockEntity energy = level.getBlockEntity(worldController.offset(0, 2, 0)) instanceof HatchBlockEntity h ? h : null;
        helper.assertTrue(hydrogen != null && oxygen != null && items != null && energy != null,
                "fuel tower input hatches must exist");
        hydrogen.tank().fill(new FluidStack(ModFluids.LIQUID_HYDROGEN.source(), 1_000), IFluidHandler.FluidAction.EXECUTE);
        oxygen.tank().fill(new FluidStack(ModFluids.LIQUID_OXYGEN.source(), 1_000), IFluidHandler.FluidAction.EXECUTE);
        items.items().insertItem(0, new ItemStack(ModRegistry.DESH_POWDER.get()), false);
        energy.energy().receiveInternal(100_000, false);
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

    /** Launch pad blueprint forms, accepts a vehicle + frame payload, and tops up propellant + cargo fuel. */
    @GameTest(template = "gametest_large", timeoutTicks = 200)
    public void launchPadLoadsRocketAndFuel(GameTestHelper helper) {
        BlockPos controllerRel = new BlockPos(7, 2, 11);
        buildStructure(helper, MultiblockType.LAUNCH_PAD, controllerRel);
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(controllerRel);
            ControllerBlockEntity controller = formedController(helper, controllerPos, MultiblockType.Kind.LAUNCH_PAD);
            controller.energy().receiveInternal(50_000, false);
            FluidTank tank = controller.fuelTank();
            helper.assertTrue(tank != null, "launch pad must have a fuel tank");
            tank.fill(new FluidStack(ModFluids.ROCKET_FUEL.source(), 8_000), IFluidHandler.FluidAction.EXECUTE);
            var handler = controller.getPayloadHandler();
            helper.assertTrue(handler != null, "launch pad must expose its vehicle slot");
            helper.assertTrue(handler.insertItem(0, new ItemStack(ModRegistry.LAUNCH_VEHICLE.get()), false).isEmpty(),
                    "vehicle inserted into the pad slot");
            ItemStack remainder = controller.acceptPayload(PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(remainder.isEmpty(), "frame module accepted into the docked vehicle");
            helper.runAfterDelay(5, () -> {
                ItemStack docked = controller.launchPadRocket();
                helper.assertTrue(!docked.isEmpty(), "vehicle should stay docked");
                helper.assertTrue(docked.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0) == 1,
                        "frame cargo should be loaded into the vehicle");
                helper.assertTrue(docked.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0).intValue() == Config.ROCKET_FUEL_CAPACITY.get().intValue(),
                        "propellant should be topped up to capacity, got "
                                + docked.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0)
                                + " cargo=" + docked.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0)
                                + " cargoFuel=" + docked.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0)
                                + " tank=" + (tank == null ? -1 : tank.getFluidAmount()));
                helper.assertTrue(docked.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0) == 4_000,
                        "remaining pad tank fuel should become cargo fuel (4000 mB)");
                helper.assertTrue(PackedData.view(controller.containerData()).get(com.adastra.dyson.menu.GuiLayout.C_MAX_PROGRESS) == 1,
                        "countdown must not start without a station receiver");
                helper.succeed();
            });
        });
    }

    /** Station receiver blueprint forms, unloads queued cargo fuel and payload, and reports full-tank backpressure. */
    @GameTest(template = "gametest_large", timeoutTicks = 260)
    public void stationReceiverUnloadsCargoAndReportsBackpressure(GameTestHelper helper) {
        BlockPos controllerRel = new BlockPos(7, 2, 14);
        buildStructure(helper, MultiblockType.SPACE_STATION_RECEIVER, controllerRel);
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(controllerRel);
            ControllerBlockEntity controller = formedController(helper, controllerPos,
                    MultiblockType.Kind.STATION_RECEIVER);
            helper.assertTrue(controller.fuelTank() != null, "receiver must have a fuel tank");
            controller.enqueueRocketFuel(4_000);
            controller.enqueueRocketCargo(PayloadModules.FRAME, 2);
            helper.assertTrue(controller.inboundFuel() == 4_000, "fuel should be queued");
            helper.assertTrue(controller.inboundCargoCount() == 2, "two modules should be queued");
            helper.runAfterDelay(80, () -> {
                ItemStack payload = controller.getPayload();
                helper.assertTrue(!payload.isEmpty() && payload.is(ModRegistry.ORBITAL_FRAME_MODULE.get()),
                        "first queued module should unload into the payload slot");
                helper.assertTrue(controller.inboundCargoCount() == 1, "second module should still be queued");
                HatchBlockEntity outputHatch = helper.getBlockEntity(new BlockPos(8, 2, 14));
                int totalFuel = controller.fuelTank().getFluidAmount() + outputHatch.tank().getFluidAmount();
                helper.assertTrue(totalFuel == 4_000,
                        "cargo fuel should unload and push to the fluid output hatch, total=" + totalFuel);
                int space = controller.fuelTank().getSpace();
                if (space > 0) {
                    controller.fuelTank().fill(new FluidStack(ModFluids.ROCKET_FUEL.source(), space),
                            IFluidHandler.FluidAction.EXECUTE);
                }
                controller.enqueueRocketFuel(1_000);
                helper.assertTrue(controller.fuelSpace() == 0,
                        "a full tank with queued fuel must report zero free space");
                helper.succeed();
            });
        });
    }

    /** Two receivers auto-assign distinct channels 0/1; a rebuilt receiver takes the lowest free channel. */
    @GameTest(template = "gametest_large", timeoutTicks = 200)
    public void channelAutoAssignAndRebuild(GameTestHelper helper) {
        BlockPos relA = new BlockPos(3, 2, 8);
        BlockPos relB = new BlockPos(11, 2, 8);
        buildStructure(helper, MultiblockType.SPACE_STATION_RECEIVER, relA);
        buildStructure(helper, MultiblockType.SPACE_STATION_RECEIVER, relB);
        helper.runAfterDelay(25, () -> {
            ControllerBlockEntity a = formedController(helper, helper.absolutePos(relA),
                    MultiblockType.Kind.STATION_RECEIVER);
            ControllerBlockEntity b = formedController(helper, helper.absolutePos(relB),
                    MultiblockType.Kind.STATION_RECEIVER);
            int ca = a.channel();
            int cb = b.channel();
            helper.assertTrue(ca != cb && ca >= 0 && cb >= 0,
                    "channels should auto-assign to distinct free values, got " + ca + " and " + cb);
            helper.setBlock(relA, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(25, () -> {
                helper.setBlock(relA, ModRegistry.SPACE_STATION_RECEIVING_MODULE_CONTROLLER.get().defaultBlockState()
                        .setValue(ControllerBlock.FACING, Direction.NORTH));
                helper.runAfterDelay(25, () -> {
                    ControllerBlockEntity rebuilt = formedController(helper, helper.absolutePos(relA),
                            MultiblockType.Kind.STATION_RECEIVER);
                    // Other tests in the same batch may own receivers too: expect the lowest channel free
                    // among all other formed receivers in this dimension.
                    java.util.Set<Integer> used = new java.util.HashSet<>();
                    used.add(cb);
                    ServerLevel testLevel = helper.getLevel();
                    for (ControllerBlockEntity other : com.adastra.dyson.world.ControllerIndex
                            .of(testLevel).stationReceivers(testLevel.dimension())) {
                        if (other != rebuilt && other.isFormed()) {
                            used.add(other.channel());
                        }
                    }
                    int expectedRebuild = 0;
                    while (used.contains(expectedRebuild)) {
                        expectedRebuild++;
                    }
                    helper.assertTrue(rebuilt.channel() == expectedRebuild,
                            "rebuilt receiver should take the lowest free channel " + expectedRebuild
                                    + ", got " + rebuilt.channel() + " (used=" + used + ")");
                    helper.succeed();
                });
            });
        });
    }

    /** Controller NBT save/load round trip keeps formed state, turntable side, energy and payload slot. */
    @GameTest(template = "gametest_platform", timeoutTicks = 200)
    public void controllerNbtRoundTrip(GameTestHelper helper) {
        buildTurntable(helper);
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(CONTROLLER);
            ControllerBlockEntity controller = formedTurntable(helper, controllerPos);
            controller.setTurntableInputSide(1);
            controller.energy().receiveInternal(12_345, false);
            controller.setPayload(PayloadModules.stackFor(PayloadModules.SAIL));
            CompoundTag tag = controller.saveWithId(level.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(controllerPos, controller.getBlockState(), tag,
                    level.registryAccess());
            helper.assertTrue(loaded instanceof ControllerBlockEntity copy, "loaded block entity should be a controller");
            ControllerBlockEntity copy = (ControllerBlockEntity) loaded;
            helper.assertTrue(copy.isFormed(), "formed flag should persist");
            helper.assertTrue(copy.turntableInput() == 1, "turntable input side should persist");
            helper.assertTrue(copy.energy().getEnergyStored() == 12_345, "energy buffer should persist");
            helper.assertTrue(copy.getPayload().is(ModRegistry.SOLAR_SAIL_MODULE.get()), "payload slot should persist");
            helper.succeed();
        });
    }

    /** Right-click interactions: payload dismantler returns materials; a held launch vehicle loads 1 frame and rejects a second. */
    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void payloadInteractionsDismantleAndLoadRocket(GameTestHelper helper) {
        BlockPos beltRel = new BlockPos(5, 2, 5);
        helper.setBlock(beltRel, belt(Direction.EAST));
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos beltPos = helper.absolutePos(beltRel);
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            PayloadModuleEntity toDismantle = PayloadRouting.spawnOnNode(level, beltPos,
                    PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(toDismantle != null, "frame payload should spawn on the belt");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.PAYLOAD_DISMANTLER.get()));
            toDismantle.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(toDismantle.isRemoved(), "dismantled payload should be removed");
            helper.assertTrue(player.getInventory().countItem(ModRegistry.SPECIAL_STEEL_FRAME.get().asItem()) >= 32,
                    "dismantling a frame should return 32 special steel frames");
            helper.assertTrue(player.getInventory().countItem(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get().asItem()) >= 6,
                    "dismantling a frame should return 6 cryo-infused energy pipes");
            ItemStack rocket = new ItemStack(ModRegistry.LAUNCH_VEHICLE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, rocket);
            PayloadModuleEntity frame = PayloadRouting.spawnOnNode(level, beltPos,
                    PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(frame != null, "frame should spawn on the belt");
            frame.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(frame.isRemoved(), "frame should be loaded into the held launch vehicle");
            helper.assertTrue(rocket.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0) == 1,
                    "rocket cargo should be 1 frame");
            PayloadModuleEntity second = PayloadRouting.spawnOnNode(level, beltPos,
                    PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(second != null, "second frame should spawn on the belt");
            second.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(!second.isRemoved(), "second frame must stay on the belt");
            helper.assertTrue(rocket.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0) == 1,
                    "rocket cargo must stay at 1 frame");
            helper.succeed();
        });
    }

    // ---- other multiblock structures form from the blueprint --------------------------------

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void frameAssemblerFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.ORBITAL_FRAME_ASSEMBLER, new BlockPos(7, 2, 13));
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void sailAssemblerFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.SOLAR_SAIL_ASSEMBLER, new BlockPos(7, 2, 6));
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void fuelTowerFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.ORBITAL_FUEL_SYNTHESIS_TOWER, new BlockPos(7, 2, 8));
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void assemblyTableFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.ADVANCED_ENGINEER_ASSEMBLY_TABLE, new BlockPos(7, 2, 14));
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void deconstructorFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.DYSON_MODULE_DECONSTRUCTOR, new BlockPos(7, 2, 13));
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void laserReceiverFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.LASER_RECEIVER, new BlockPos(7, 2, 6));
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void advancedLaserReceiverFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.ADVANCED_LASER_RECEIVER, new BlockPos(7, 2, 11));
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void launchMatrixFormsFromBlueprint(GameTestHelper helper) {
        assertStructureForms(helper, MultiblockType.LAUNCH_MATRIX, new BlockPos(7, 2, 13));
    }

    private void assertStructureForms(GameTestHelper helper, MultiblockType type, BlockPos relativeController) {
        buildStructure(helper, type, relativeController);
        helper.runAfterDelay(25, () -> {
            ControllerBlockEntity controller = formedController(helper, helper.absolutePos(relativeController),
                    type.kind);
            helper.assertTrue(controller != null, type.name() + " should form from its blueprint");
            helper.succeed();
        });
    }

    // ---- fuel tower: works in overworld, refuses to run in the solar station -----------------

    @GameTest(template = "gametest_large", timeoutTicks = 200)
    public void fuelTowerRunsInOverworld(GameTestHelper helper) {
        BlockPos controllerRel = new BlockPos(7, 2, 8);
        buildStructure(helper, MultiblockType.ORBITAL_FUEL_SYNTHESIS_TOWER, controllerRel);
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos controllerPos = helper.absolutePos(controllerRel);
            ControllerBlockEntity controller = formedController(helper, controllerPos,
                    MultiblockType.Kind.FUEL_TOWER);
            fillFuelTowerInputs(helper, level, controllerPos);
            helper.runAfterDelay(60, () -> {
                int progress = PackedData.view(controller.containerData()).get(
                        com.adastra.dyson.menu.GuiLayout.C_PROGRESS);
                helper.assertTrue(progress > 0, "fuel tower should run in the overworld, progress=" + progress);
                helper.succeed();
            });
        });
    }

    // ---- launch matrix: refuses in the overworld, deploys in the solar station ----------------

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void launchMatrixRefusesInOverworld(GameTestHelper helper) {
        BlockPos controllerRel = new BlockPos(7, 2, 13);
        buildStructure(helper, MultiblockType.LAUNCH_MATRIX, controllerRel);
        helper.runAfterDelay(25, () -> {
            ControllerBlockEntity controller = formedController(helper, helper.absolutePos(controllerRel),
                    MultiblockType.Kind.LAUNCH_MATRIX);
            controller.energy().receiveInternal(10_000, false);
            controller.fuelTank().fill(new FluidStack(ModFluids.ROCKET_FUEL.source(), 1_000),
                    IFluidHandler.FluidAction.EXECUTE);
            ItemStack remainder = controller.acceptPayload(PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(!remainder.isEmpty(), "launch matrix must reject payloads outside the solar station");
            helper.succeed();
        });
    }

    // ---- multi-belt routing and energy pipe transmission -------------------------------------

    @GameTest(template = "gametest_large", timeoutTicks = 160)
    public void payloadRidesAcrossMultipleBelts(GameTestHelper helper) {
        BlockPos first = new BlockPos(3, 2, 5);
        helper.setBlock(first, belt(Direction.EAST));
        helper.setBlock(new BlockPos(4, 2, 5), belt(Direction.EAST));
        helper.setBlock(new BlockPos(5, 2, 5), belt(Direction.EAST));
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            PayloadModuleEntity payload = PayloadRouting.spawnOnNode(level, helper.absolutePos(first),
                    PayloadModules.stackFor(PayloadModules.FRAME));
            helper.assertTrue(payload != null, "payload should spawn on the first belt");
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(helper.absolutePos(new BlockPos(5, 2, 5)).equals(payload.currentNode()),
                        "payload should ride three belts to the end, at " + payload.currentNode());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "gametest_large", timeoutTicks = 120)
    public void energyPipeTransmitsBetweenHatches(GameTestHelper helper) {
        BlockPos sourceRel = new BlockPos(4, 2, 5);
        BlockPos pipeRel = new BlockPos(5, 2, 5);
        BlockPos sinkRel = new BlockPos(6, 2, 5);
        helper.setBlock(sourceRel, ModRegistry.ENERGY_OUTPUT_HATCH.get());
        helper.setBlock(sinkRel, ModRegistry.ENERGY_INPUT_HATCH.get());
        helper.setBlock(pipeRel, ModRegistry.REDSTONE_ENERGY_PIPE.get().defaultBlockState()
                .setValue(EnergyPipeBlock.EAST, EnergyPipeBlock.PortState.OPEN)
                .setValue(EnergyPipeBlock.WEST, EnergyPipeBlock.PortState.OPEN));
        helper.runAfterDelay(5, () -> {
            HatchBlockEntity source = helper.getBlockEntity(sourceRel);
            HatchBlockEntity sink = helper.getBlockEntity(sinkRel);
            source.energy().receiveInternal(5_000, false);
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(sink.energy().getEnergyStored() > 0,
                        "energy pipe should push energy into the input hatch, sink=" + sink.energy().getEnergyStored());
                helper.assertTrue(source.energy().getEnergyStored() < 5_000,
                        "source hatch should lose energy, left=" + source.energy().getEnergyStored());
                helper.succeed();
            });
        });
    }

    // ---- cross-dimension cargo launch: launch pad -> solar station receiver -------------------
}
