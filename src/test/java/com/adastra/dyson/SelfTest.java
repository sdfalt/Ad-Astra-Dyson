package com.adastra.dyson;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.entity.TurntableCollisionEntity;
import com.adastra.dyson.compat.ProcessLayout;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.util.ChannelRules;
import com.adastra.dyson.util.LaunchRules;
import com.adastra.dyson.util.ReceiverFuelRules;
import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.world.DysonRingData;
import com.adastra.dyson.world.PayloadRecovery;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.SolarStation;
import com.adastra.dyson.world.TurntableRouting;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Dependency-free self tests, run by {@code ./gradlew selfTest --offline} (also wired into
 * {@code check}/{@code build}). Exits with status 1 when any check fails.
 *
 * <p>They cover the logic that used to be verified by throw-away server scripts: the 16-bit
 * container-data packing (P0), the Dyson ring stage machine, the shared process layout/text and
 * the language file consistency (every translation key referenced from Java must exist in both
 * zh_cn and en_us, and both files must have identical key sets).</p>
 */
public final class SelfTest {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private SelfTest() {
    }

    public static void main(String[] args) throws IOException {
        packedDataRoundTrip();
        packedDataLayout();
        dysonRingStages();
        processText();
        processLayoutGeometry();
        langParityAndReferences();
        advancementTree();
        launchRules();
        channelAssignment();
        receiverFuelRules();
        infoPanelGeometry();
        turntableAlignment();
        turntableGeometry();
        payloadRecovery();
        System.out.println();
        System.out.println("SelfTest: " + passed + " passed, " + failures.size() + " failed");
        for (String failure : failures) {
            System.out.println("FAIL: " + failure);
        }
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failures.add(name);
        }
    }

    // ---- P0: 32-bit container data must survive the 16-bit vanilla wire ------------------------

    private static void packedDataRoundTrip() {
        int[] values = {0, 1, 100, 4096, 16000, 32767, 32768, 50000, 200000, 200000000,
                2100000000, Integer.MAX_VALUE, -1, -5872, 65535, 65536};
        int n = values.length;
        ContainerData logical = new ContainerData() {
            @Override
            public int get(int index) {
                return values[index];
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return n;
            }
        };
        ContainerData packed = PackedData.pack(logical);
        check("packed slot count", packed.getCount() == n * PackedData.SLOTS_PER_VALUE);
        // Simulate the vanilla wire: the server writes writeShort(value), the client reads readShort().
        short[] wire = new short[packed.getCount()];
        for (int i = 0; i < wire.length; i++) {
            wire[i] = (short) packed.get(i);
        }
        ContainerData client = new ContainerData() {
            @Override
            public int get(int index) {
                return wire[index];
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return wire.length;
            }
        };
        PackedData.View view = PackedData.view(client);
        for (int k = 0; k < n; k++) {
            check("packed round trip " + values[k], view.get(k) == values[k]);
        }
    }

    private static void packedDataLayout() {
        check("slot count for 17 logical values", PackedData.slotCount(17) == 34);
        check("low half of 200,000,000", PackedData.low(200_000_000) == 49_664);
        check("high half of 200,000,000", PackedData.high(200_000_000) == 3_051);
        check("high half of 50,000", PackedData.high(50_000) == 0);
        check("high half of 2,100,000,000", PackedData.high(2_100_000_000) == 32_043);
    }

    // ---- Dyson ring stage machine -----------------------------------------------------------

    private static void dysonRingStages() {
        DysonRingData data = new DysonRingData();
        check("fresh ring index", data.currentRing() == 0);
        check("fresh generation", data.totalGeneration() == 0);
        check("sail blocked before frames complete", !data.tryDeploySail());
        boolean frames = true;
        for (int i = 0; i < 64; i++) {
            frames &= data.tryDeployFrame();
        }
        check("64 frames accepted", frames);
        check("65th frame rejected", !data.tryDeployFrame());
        boolean sails = true;
        for (int i = 0; i < 128; i++) {
            sails &= data.tryDeploySail();
        }
        check("128 sails accepted", sails);
        check("ring 0 complete", data.isComplete(0));
        check("ring 0 generation", data.totalGeneration() == 4096);
        check("next ring selected", data.currentRing() == 1);

        int[] framesNeeded = {128, 256, 512};
        int[] sailsNeeded = {256, 512, 1024};
        for (int ring = 1; ring < DysonRingData.STAGES; ring++) {
            for (int i = 0; i < framesNeeded[ring - 1]; i++) {
                data.tryDeployFrame();
            }
            for (int i = 0; i < sailsNeeded[ring - 1]; i++) {
                data.tryDeploySail();
            }
            check("ring " + ring + " complete", data.isComplete(ring));
        }
        check("all rings complete", data.currentRing() == DysonRingData.STAGES);
        check("2.1 billion budget", data.totalGeneration() == 2_100_000_000);
        check("no payload accepted after completion", !data.tryDeployFrame() && !data.tryDeploySail());
    }

    // ---- shared process text / layout --------------------------------------------------------

    private static void processText() {
        check("seconds 40", "2s".equals(MachineProcess.secondsText(40)));
        check("seconds 100", "5s".equals(MachineProcess.secondsText(100)));
        check("seconds 30", "1.5s".equals(MachineProcess.secondsText(30)));
        MachineProcess process = MachineProcess.of(List.of(), List.of(), List.of(), List.of(), 200, 25);
        check("process stats flag", process.hasStats());
        check("process seconds text", "10s".equals(process.secondsText()));
        check("zero duration has no stats", !MachineProcess.of(List.of(), List.of(), List.of(), List.of(), 0, 0).hasStats());
    }

    private static void processLayoutGeometry() {
        ProcessLayout.Box single = ProcessLayout.of(1, 0, 1, 0);
        check("single-input width", single.width() == 154);
        check("single-input arrow x", single.arrowX() == 66);
        check("single-input out x", single.outX() == 94);

        ProcessLayout.Box wide = ProcessLayout.of(6, 0, 1, 0);
        check("6-input width", wide.width() == 214);
        check("6-input arrow x", wide.arrowX() == 126);
        check("6-input out x", wide.outX() == 154);

        ProcessLayout.Box fluids = ProcessLayout.of(0, 3, 0, 3);
        check("3+3 fluid width", fluids.width() == 174);
        check("3+3 fluid arrow x", fluids.arrowX() == 66);
        check("3+3 fluid out x", fluids.outX() == 94);

        List<MachineProcess> recipes = List.of(
                MachineProcess.of(List.of(), List.of(), List.of(), List.of(), 200, 25),
                // Six null item slots: the layout only counts list sizes, so no item registry is needed.
                new MachineProcess(java.util.Arrays.asList(new net.minecraft.world.item.ItemStack[6]),
                        List.of(), List.of(), List.of(), 400, 50));
        ProcessLayout.Box forList = ProcessLayout.forProcesses(recipes);
        check("category sized to widest recipe", forList.width() == 214 && forList.arrowX() == 126 && forList.outX() == 154);
        check("height with stats", ProcessLayout.height(40) == 64);
        check("height without stats", ProcessLayout.height(0) == 56);
    }

    // ---- launch pad launch conditions / structural invariants -------------------------------

    private static void launchRules() {
        check("launch mode count", LaunchRules.MODE_COUNT == 3);
        check("default launch mode is payload full", LaunchRules.DEFAULT_MODE == LaunchRules.MODE_PAYLOAD_FULL);
        check("next mode cycles", LaunchRules.nextMode(0) == 1 && LaunchRules.nextMode(1) == 2
                && LaunchRules.nextMode(2) == 0);
        check("invalid mode clamped", LaunchRules.clampMode(-1) == 0 && LaunchRules.clampMode(99) == 0);
        check("mode label keys", LaunchRules.modeLabelKey(0).endsWith(".payload")
                && LaunchRules.modeLabelKey(1).endsWith(".fuel") && LaunchRules.modeLabelKey(2).endsWith(".both"));
        check("mode full keys", LaunchRules.modeFullKey(0).endsWith(".full.payload")
                && LaunchRules.modeFullKey(1).endsWith(".full.fuel") && LaunchRules.modeFullKey(2).endsWith(".full.both"));
        check("solar station dimension predicate", SolarStation.isSolarStation(SolarStation.DIMENSION)
                && !SolarStation.isSolarStation(Level.OVERWORLD) && !SolarStation.isSolarStation(Level.NETHER));
        check("frame payload full", LaunchRules.isPayloadFull(1));
        check("no payload not full", !LaunchRules.isPayloadFull(0));
        check("partial sails not full", !LaunchRules.isPayloadFull(-5));
        check("six sails full", LaunchRules.isPayloadFull(-6));
        check("payload mode waits for partial sails",
                !LaunchRules.isLaunchReady(LaunchRules.MODE_PAYLOAD_FULL, -5, 0, 8000));
        check("payload mode ready with frame",
                LaunchRules.isLaunchReady(LaunchRules.MODE_PAYLOAD_FULL, 1, 0, 8000));
        check("fuel mode waits for partial fuel",
                !LaunchRules.isLaunchReady(LaunchRules.MODE_FUEL_FULL, 0, 7999, 8000));
        check("fuel mode ready with full fuel",
                LaunchRules.isLaunchReady(LaunchRules.MODE_FUEL_FULL, 0, 8000, 8000));
        check("fuel mode ignores payload",
                LaunchRules.isLaunchReady(LaunchRules.MODE_FUEL_FULL, -2, 8000, 8000));
        check("both mode needs payload",
                !LaunchRules.isLaunchReady(LaunchRules.MODE_BOTH_FULL, 0, 8000, 8000));
        check("both mode needs fuel",
                !LaunchRules.isLaunchReady(LaunchRules.MODE_BOTH_FULL, 1, 4000, 8000));
        check("both mode ready when both full",
                LaunchRules.isLaunchReady(LaunchRules.MODE_BOTH_FULL, 1, 8000, 8000));
        check("disabled fuel tank falls back to payload",
                LaunchRules.isLaunchReady(LaunchRules.MODE_FUEL_FULL, 1, 0, 0)
                        && !LaunchRules.isLaunchReady(LaunchRules.MODE_FUEL_FULL, -1, 0, 0));
        check("station receiver requires fluid output hatch",
                MultiblockType.SPACE_STATION_RECEIVER.requiredHatchCounts()
                        .getOrDefault(HatchKind.FLUID_OUTPUT, 0) == 1);
        check("launch pad requires fluid input hatch",
                MultiblockType.LAUNCH_PAD.requiredHatchCounts()
                        .getOrDefault(HatchKind.FLUID_INPUT, 0) == 1);
        check("controller data layout", GuiLayout.C_DATA_COUNT == 22 && GuiLayout.C_CHANNEL == 17
                && GuiLayout.C_LAUNCH_MODE == 18 && GuiLayout.C_ANIM_TICKS == 19
                && GuiLayout.C_INBOUND_CARGO == 20 && GuiLayout.C_INBOUND_FUEL == 21);
        check("channel clamp", com.adastra.dyson.world.ControllerChannels.clamp(-5) == 0
                && com.adastra.dyson.world.ControllerChannels.clamp(1000) == 1000
                && com.adastra.dyson.world.ControllerChannels.clamp(5000) == 1000);
        check("first free channel starts at 0", ChannelRules.firstFree(1000, v -> false) == 0);
        check("first free channel skips occupied prefix", ChannelRules.firstFree(1000, v -> v <= 2) == 3);
        check("first free channel finds gap", ChannelRules.firstFree(1000, v -> v == 0 || v == 2) == 1);
        check("first free channel respects max", ChannelRules.firstFree(2, v -> v < 2) == 2);
        check("first free channel none left", ChannelRules.firstFree(3, v -> true) == -1);
    }


    // ---- channel assignment on formation / conflict -----------------------------------------

    private static void channelAssignment() {
        // Newly built/rebuilt structure always scans from 0 for the lowest free channel.
        check("new formation takes channel 0", ChannelRules.assignOnFormation(100, false, false, 1000, v -> false) == 0);
        check("new formation skips occupied channels",
                ChannelRules.assignOnFormation(100, false, false, 1000, v -> v <= 2) == 3);
        // An already formed controller without a conflict keeps its channel.
        check("formed controller keeps its channel",
                ChannelRules.assignOnFormation(100, true, false, 1000, v -> false) == 100);
        // A duplicate channel (older save / conflict) is moved to the lowest free one.
        check("conflict moves to first free channel",
                ChannelRules.assignOnFormation(7, true, true, 1000, v -> v == 0 || v == 1) == 2);
        // Rebuilding scans from 0 even if the old channel was high.
        check("rebuild rescans from 0", ChannelRules.assignOnFormation(500, false, false, 1000, v -> v == 0) == 1);
        // No free channel left: keep the current value instead of returning -1.
        check("no free channel keeps current",
                ChannelRules.assignOnFormation(42, false, false, 3, v -> true) == 42);
        check("no free channel on conflict keeps current",
                ChannelRules.assignOnFormation(9, true, true, 3, v -> true) == 9);
    }

    // ---- receiver cargo fuel bookkeeping (unload / backpressure) ----------------------------

    private static void receiverFuelRules() {
        check("receiver space empty tank", ReceiverFuelRules.space(0, 16000, 0) == 16000);
        check("receiver space accounts for queue", ReceiverFuelRules.space(10000, 16000, 4000) == 2000);
        check("receiver space never negative", ReceiverFuelRules.space(16000, 16000, 5000) == 0);
        check("unload capped by tank space", ReceiverFuelRules.unloadAmount(8000, 12000, 16000) == 4000);
        check("unload full tank moves nothing", ReceiverFuelRules.unloadAmount(8000, 16000, 16000) == 0);
        check("unload empty tank drains queue", ReceiverFuelRules.unloadAmount(8000, 0, 16000) == 8000);
        check("deliverable capped by space", ReceiverFuelRules.deliverable(8000, 3000) == 3000);
        check("deliverable blocked by full receiver", ReceiverFuelRules.deliverable(8000, 0) == 0);
        check("deliverable keeps excess on rocket", ReceiverFuelRules.deliverable(5000, 16000) == 5000);
        check("capacity shrink leaves zero space", ReceiverFuelRules.space(16000, 8000, 0) == 0);
    }

    // ---- side information panel geometry ----------------------------------------------------

    private static void infoPanelGeometry() {
        check("info panel width", GuiLayout.INFO_PANEL_WIDTH == 128);
        check("info panel text width", GuiLayout.INFO_PANEL_TEXT_WIDTH == 116);
        check("info panel single line height", GuiLayout.infoPanelHeight(1) == 19);
        check("info panel two line height", GuiLayout.infoPanelHeight(2) == 29);
        check("info panel empty still one line", GuiLayout.infoPanelHeight(0) == 19);
        // Right of the panel when it fits (300 + 176 + 4 = 480, 480 + 128 <= 798).
        check("info panel placed right", GuiLayout.infoPanelX(300, 176, 800) == 480);
        // Right does not fit -> left of the panel (500 - 4 - 128 = 368).
        check("info panel falls back to left", GuiLayout.infoPanelX(500, 176, 800) == 368);
        // Too narrow for both sides -> clamped inside the screen (200 - 128 - 2 = 70).
        check("info panel clamped on narrow screen", GuiLayout.infoPanelX(300, 176, 200) == 70);
        // Extremely narrow screen -> stays at the left edge.
        check("info panel clamped on tiny screen", GuiLayout.infoPanelX(100, 176, 100) == 2);
        check("info panel y follows top", GuiLayout.infoPanelY(20, 80, 400) == 20);
        check("info panel y clamped on short screen", GuiLayout.infoPanelY(300, 80, 200) == 118);
    }

    // ---- turntable alignment (base sits one block below the belt layer) ---------------------

    private static void turntableAlignment() {
        check("turntable rail layer is one above base", TurntableRouting.TURNTABLE_RAIL_OFFSET == 1);
        check("turntable disc sits on base top", Math.abs(TurntableRouting.DISC_OFFSET_Y - 1.0) < 1e-9);
        check("turntable disc is as thick as a belt", Math.abs(TurntableRouting.DISC_THICKNESS - PayloadRouting.RAIL_TOP) < 1e-9);
        check("turntable disc top flush with belt surface",
                Math.abs(TurntableRouting.DISC_OFFSET_Y + TurntableRouting.DISC_THICKNESS
                        - (TurntableRouting.TURNTABLE_RAIL_OFFSET + PayloadRouting.RAIL_TOP)) < 1e-9);
        double restOnDisc = TurntableRouting.DISC_OFFSET_Y + TurntableRouting.DISC_THICKNESS;
        double restOnBelt = TurntableRouting.TURNTABLE_RAIL_OFFSET + PayloadRouting.RAIL_TOP;
        check("turntable payload rests level with belt payloads", Math.abs(restOnDisc - restOnBelt) < 1e-9);
        check("turntable collision slab matches disc",
                Math.abs(TurntableCollisionEntity.THICKNESS - TurntableRouting.DISC_THICKNESS) < 1e-9
                        && TurntableCollisionEntity.HALF == 3.5);
    }

    // ---- turntable routing geometry (pure helpers, no world needed) -------------------------

    private static void turntableGeometry() {
        // Side directions / outer-row offsets relative to the controller facing.
        check("side rail offset north/front", TurntableRouting.sideRailOffset(Direction.NORTH, 0).equals(new BlockPos(0, 0, -4)));
        check("side rail offset north/right", TurntableRouting.sideRailOffset(Direction.NORTH, 1).equals(new BlockPos(4, 0, 0)));
        check("side rail offset north/back", TurntableRouting.sideRailOffset(Direction.NORTH, 2).equals(new BlockPos(0, 0, 4)));
        check("side rail offset north/left", TurntableRouting.sideRailOffset(Direction.NORTH, 3).equals(new BlockPos(-4, 0, 0)));
        check("side rail offset east/front", TurntableRouting.sideRailOffset(Direction.EAST, 0).equals(new BlockPos(4, 0, 0)));
        check("side rail offset east/right", TurntableRouting.sideRailOffset(Direction.EAST, 1).equals(new BlockPos(0, 0, 4)));
        check("negative side wraps", TurntableRouting.sideDirection(Direction.NORTH, -1) == Direction.WEST);
        check("outer row has 7 cells", TurntableRouting.outerRowOffsets(Direction.NORTH, 0).size() == 7);
        check("outer row starts at centre", TurntableRouting.outerRowOffsets(Direction.NORTH, 0).get(0).equals(new BlockPos(0, 0, -4)));
        check("outer row reaches edge", TurntableRouting.outerRowOffsets(Direction.NORTH, 0).contains(new BlockPos(3, 0, -4))
                && TurntableRouting.outerRowOffsets(Direction.NORTH, 0).contains(new BlockPos(-3, 0, -4)));

        // entrySideFor: distance 4 on any side, off-centre up to 3, wrong layer/distance rejected.
        check("entry side front", TurntableRouting.entrySideFor(0, -4, Direction.NORTH) == 0);
        check("entry side right", TurntableRouting.entrySideFor(4, 0, Direction.NORTH) == 1);
        check("entry side back", TurntableRouting.entrySideFor(0, 4, Direction.NORTH) == 2);
        check("entry side left", TurntableRouting.entrySideFor(-4, 0, Direction.NORTH) == 3);
        check("entry side off-centre accepted", TurntableRouting.entrySideFor(3, -4, Direction.NORTH) == 0
                && TurntableRouting.entrySideFor(-3, -4, Direction.NORTH) == 0);
        check("entry side rejects distance 5", TurntableRouting.entrySideFor(0, -5, Direction.NORTH) == -1);
        check("entry side rejects rim distance", TurntableRouting.entrySideFor(0, -3, Direction.NORTH) == -1);
        check("entry side rejects tangent overflow", TurntableRouting.entrySideFor(4, 4, Direction.NORTH) == -1);
        check("entry side follows facing", TurntableRouting.entrySideFor(4, 0, Direction.EAST) == 0
                && TurntableRouting.entrySideFor(0, 4, Direction.EAST) == 1);

        // rimSideFor: rim cells (distance 3) on the outward side only.
        check("rim side front centre", TurntableRouting.rimSideFor(0, -3, Direction.NORTH, Direction.NORTH) == 0);
        check("rim side front off-centre", TurntableRouting.rimSideFor(2, -3, Direction.NORTH, Direction.NORTH) == 0);
        check("rim side rejects inner cell", TurntableRouting.rimSideFor(0, -2, Direction.NORTH, Direction.NORTH) == -1);
        check("rim side rejects wrong outward", TurntableRouting.rimSideFor(0, -3, Direction.SOUTH, Direction.NORTH) == -1);
        check("rim side right", TurntableRouting.rimSideFor(3, 0, Direction.EAST, Direction.NORTH) == 1);

        // Output side status: outward belt = usable, only inward belts = blocked, none = empty.
        check("output status ready", TurntableRouting.outputSideStatusFor(true, true) == 0);
        check("output status inward only", TurntableRouting.outputSideStatusFor(true, false) == 1);
        check("output status no belt", TurntableRouting.outputSideStatusFor(false, false) == 2);
        check("output status outward wins", TurntableRouting.outputSideStatusFor(false, true) == 0);

        // pointsIntoDisc works on plain geometry (client-side output status without the server index).
        BlockPos discCenter = new BlockPos(0, 70, 0);
        int discRailY = 71;
        check("belt pointing into disc", TurntableRouting.pointsIntoDisc(new BlockPos(0, discRailY, -4),
                Direction.SOUTH, discCenter, discRailY));
        check("belt pointing away from disc", !TurntableRouting.pointsIntoDisc(new BlockPos(0, discRailY, -4),
                Direction.NORTH, discCenter, discRailY));
        check("side belt pointing into disc", TurntableRouting.pointsIntoDisc(new BlockPos(4, discRailY, 0),
                Direction.WEST, discCenter, discRailY));
        check("parallel belt does not feed disc", !TurntableRouting.pointsIntoDisc(new BlockPos(4, discRailY, 0),
                Direction.NORTH, discCenter, discRailY));
        check("belt on wrong layer does not feed disc", !TurntableRouting.pointsIntoDisc(new BlockPos(0, 70, -4),
                Direction.SOUTH, discCenter, discRailY));
        check("distant belt does not feed disc", !TurntableRouting.pointsIntoDisc(new BlockPos(0, discRailY, -6),
                Direction.SOUTH, discCenter, discRailY));

        // Payload rest height: a belt on the rail layer and the disc of a turntable one block
        // below are at exactly the same height (no step between belt and disc).
        int railY = 70;
        double beltSurface = railY + PayloadRouting.RAIL_TOP;
        double discSurface = (railY - TurntableRouting.TURNTABLE_RAIL_OFFSET) + TurntableRouting.turntableSurfaceOffset();
        check("payload surface continuous belt to disc", Math.abs(beltSurface - discSurface) < 1e-9);
        check("disc surface matches disc top",
                Math.abs(TurntableRouting.turntableSurfaceOffset()
                        - (TurntableRouting.DISC_OFFSET_Y + TurntableRouting.DISC_THICKNESS)) < 1e-9);
    }

    // ---- payload recovery when its rail node disappears --------------------------------------

    private static void payloadRecovery() {
        BlockPos near = new BlockPos(10, 70, 10);
        check("recovery keeps a valid node", near.equals(
                PayloadRecovery.findRecoveryNode(near, p -> p.equals(near))));
        BlockPos adjacent = new BlockPos(11, 70, 10);
        check("recovery checks immediate neighbours", adjacent.equals(
                PayloadRecovery.findRecoveryNode(near, p -> p.equals(adjacent))));
        BlockPos below = new BlockPos(10, 69, 10);
        check("recovery checks one layer below", below.equals(
                PayloadRecovery.findRecoveryNode(near, p -> p.equals(below))));
        BlockPos outerRow = new BlockPos(14, 70, 10);
        check("recovery finds belt on broken turntable outer row", outerRow.equals(
                PayloadRecovery.findRecoveryNode(near, p -> p.equals(outerRow))));
        BlockPos diagonal = new BlockPos(12, 70, 12);
        check("recovery searches rings up to radius 4", diagonal.equals(
                PayloadRecovery.findRecoveryNode(near, p -> p.equals(diagonal))));
        BlockPos tooFar = new BlockPos(15, 70, 10);
        check("recovery ignores nodes beyond radius 4", PayloadRecovery.findRecoveryNode(near, p -> p.equals(tooFar)) == null);
        check("recovery returns null when nothing is near", PayloadRecovery.findRecoveryNode(near, p -> false) == null);
        // Path blocking: a wall spanning the full one-cell margin (z=9..11 at x=12) rejects the ring candidate.
        check("recovery blocked by full wall", PayloadRecovery.findRecoveryNode(near, p -> p.equals(outerRow),
                p -> p.getX() == 12 && p.getZ() >= 9 && p.getZ() <= 11 && p.getY() >= 69 && p.getY() <= 71) == null);
        // A single blocked cell is detoured around (BFS through the expanded bounding box).
        check("recovery detours around single wall cell", outerRow.equals(PayloadRecovery.findRecoveryNode(near,
                p -> p.equals(outerRow), p -> p.equals(new BlockPos(12, 70, 10)))));
        // Two blocked cells leave the z=9 side open; three block the whole margin.
        check("recovery detours around two-cell wall", outerRow.equals(PayloadRecovery.findRecoveryNode(near,
                p -> p.equals(outerRow), p -> p.equals(new BlockPos(12, 70, 10)) || p.equals(new BlockPos(12, 70, 11)))));
        check("recovery passes clear path", outerRow.equals(PayloadRecovery.findRecoveryNode(near,
                p -> p.equals(outerRow), p -> p.equals(new BlockPos(12, 71, 10)))));
        check("recovery adjacent neighbour ignores path",
                adjacent.equals(PayloadRecovery.findRecoveryNode(near, p -> p.equals(adjacent), p -> true)));
        // L-shaped detour: the direct path is blocked at (11,70,10) but the BFS goes around it.
        check("recovery allows L-shaped detour", diagonal.equals(PayloadRecovery.findRecoveryNode(near,
                p -> p.equals(diagonal), p -> p.equals(new BlockPos(11, 70, 10)))));
        // Topology epoch bumps on route invalidation so open turntable panels refresh immediately.
        long beforeEpoch = PayloadRouting.routeEpoch();
        PayloadRouting.invalidateRoutes();
        check("route epoch advances", PayloadRouting.routeEpoch() > beforeEpoch);
        long beforeLevelEpoch = PayloadRouting.routeEpoch(null);
        PayloadRouting.invalidateRoutes(null);
        check("global route epoch advances via level overload", PayloadRouting.routeEpoch(null) > beforeLevelEpoch);
    }

    // ---- language files ----------------------------------------------------------------------

    private static final Pattern KEY_LITERAL = Pattern.compile("\"((?:gui|jei|jade|message)\\.ad_astra_dyson\\.[a-z0-9_.]+)\"");

    private static void langParityAndReferences() throws IOException {
        Path zhPath = Path.of("src/main/resources/assets/ad_astra_dyson/lang/zh_cn.json");
        Path enPath = Path.of("src/main/resources/assets/ad_astra_dyson/lang/en_us.json");
        JsonObject zh = JsonParser.parseString(Files.readString(zhPath, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject en = JsonParser.parseString(Files.readString(enPath, StandardCharsets.UTF_8)).getAsJsonObject();

        Set<String> zhKeys = new TreeSet<>(zh.keySet());
        Set<String> enKeys = new TreeSet<>(en.keySet());
        Set<String> onlyZh = new TreeSet<>(zhKeys);
        onlyZh.removeAll(enKeys);
        Set<String> onlyEn = new TreeSet<>(enKeys);
        onlyEn.removeAll(zhKeys);
        check("zh_cn/en_us key sets identical (only zh: " + onlyZh + ", only en: " + onlyEn + ")", onlyZh.isEmpty() && onlyEn.isEmpty());

        String[] reasonKeys = {
                "gui.ad_astra_dyson.reason.invalid_facing",
                "gui.ad_astra_dyson.reason.controller_position",
                "gui.ad_astra_dyson.reason.casing",
                "gui.ad_astra_dyson.reason.interior",
                "gui.ad_astra_dyson.reason.multiple_controllers",
                "gui.ad_astra_dyson.reason.missing_part",
                "gui.ad_astra_dyson.reason.missing_hatch",
        };
        for (String key : reasonKeys) {
            check("reason key present " + key, zh.has(key) && en.has(key));
        }
        String collisionKey = "entity.ad_astra_dyson.turntable_collision";
        check("turntable collision entity name present", zh.has(collisionKey) && en.has(collisionKey));

        // Every literal gui./jei. key referenced from the Java sources must exist in both files.
        Set<String> missingZh = new TreeSet<>();
        Set<String> missingEn = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String source = Files.readString(file, StandardCharsets.UTF_8);
                Matcher matcher = KEY_LITERAL.matcher(source);
                while (matcher.find()) {
                    String key = matcher.group(1);
                    if (key.endsWith(".")) {
                        continue; // dynamically completed prefix (e.g. turntable.side. + n)
                    }
                    if (!zh.has(key)) {
                        missingZh.add(key + " (" + file.getFileName() + ")");
                    }
                    if (!en.has(key)) {
                        missingEn.add(key + " (" + file.getFileName() + ")");
                    }
                }
            }
        }
        check("all referenced keys present in zh_cn: " + missingZh, missingZh.isEmpty());
        check("all referenced keys present in en_us: " + missingEn, missingEn.isEmpty());
    }

    // ---- advancement tree --------------------------------------------------------------------

    private static void advancementTree() throws IOException {
        Path root = Path.of("src/main/resources/data/ad_astra_dyson/advancement");
        if (!Files.isDirectory(root)) {
            check("advancement directory present", false);
            return;
        }
        JsonObject zh = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/ad_astra_dyson/lang/zh_cn.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject en = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/ad_astra_dyson/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Set<String> ids = new TreeSet<>();
        List<Path> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(root)) {
            walk.filter(p -> p.toString().endsWith(".json")).forEach(files::add);
        }
        check("advancement count", files.size() >= 8);
        for (Path file : files) {
            String relative = root.relativize(file).toString().replace('\\', '/');
            ids.add("ad_astra_dyson:" + relative.substring(0, relative.length() - ".json".length()));
        }
        for (Path file : files) {
            String relative = root.relativize(file).toString().replace('\\', '/');
            String id = "ad_astra_dyson:" + relative.substring(0, relative.length() - ".json".length());
            JsonObject adv = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            check("advancement has criteria " + id, adv.has("criteria") && adv.getAsJsonObject("criteria").size() > 0);
            if (adv.has("parent")) {
                check("advancement parent exists " + id, ids.contains(adv.get("parent").getAsString()));
            } else {
                check("only root has no parent " + id, id.endsWith("/root"));
            }
            JsonObject display = adv.getAsJsonObject("display");
            check("advancement has icon " + id, display.has("icon") && display.getAsJsonObject("icon").has("id"));
            for (String field : new String[]{"title", "description"}) {
                String key = display.getAsJsonObject(field).get("translate").getAsString();
                check("advancement " + field + " key in zh_cn " + key, zh.has(key));
                check("advancement " + field + " key in en_us " + key, en.has(key));
            }
        }
    }
}
