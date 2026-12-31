package com.adastra.dyson.multiblock;

import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.HatchBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Validates a {@link MultiblockType} box around a controller. */
public final class MultiblockValidator {
    /**
     * Localizable validation failure: a language key plus its (translatable) arguments. Nothing is
     * resolved to a plain string on the server, so the client renders the reason in its own
     * language and block names inside it are translated client-side too.
     */
    public record Reason(String key, List<Component> args) {
        public static final Reason NONE = new Reason("", List.of());

        public static Reason text(String key) {
            return new Reason(key, List.of());
        }

        public static Reason of(String key, Component... args) {
            return new Reason(key, List.of(args));
        }

        public boolean isEmpty() {
            return key.isEmpty();
        }

        /** Translatable component shown in the controller GUI / tooltip. */
        public Component toComponent() {
            return key.isEmpty() ? Component.empty() : Component.translatable(key, args.toArray());
        }
    }

    public static final class Match {
        public final boolean formed;
        public final Reason reason;
        public final Map<HatchKind, List<BlockPos>> hatches;

        private Match(boolean formed, Reason reason, Map<HatchKind, List<BlockPos>> hatches) {
            this.formed = formed;
            this.reason = reason;
            this.hatches = hatches;
        }

        public static Match fail(Reason reason) {
            return new Match(false, reason, new EnumMap<>(HatchKind.class));
        }
    }

    private MultiblockValidator() {
    }

    private static String path(Block block) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
        return key == null ? "" : key.getPath();
    }

    public static Match validate(Level level, BlockPos origin, Direction facing, MultiblockType type) {
        if (facing == null || facing.getAxis() == Direction.Axis.Y) {
            return Match.fail(Reason.text("gui.ad_astra_dyson.reason.invalid_facing"));
        }
        Direction right = facing.getClockWise();
        int w = type.width;
        int d = type.depth;
        int h = type.height;
        Map<HatchKind, List<BlockPos>> hatches = new EnumMap<>(HatchKind.class);
        Map<String, Integer> counts = new HashMap<>();
        int controllers = 0;
        Reason firstProblem = null;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int ly = 0; ly < h; ly++) {
            for (int lz = 0; lz < d; lz++) {
                for (int lx = 0; lx < w; lx++) {
                    if (MultiblockBlueprint.openTop(type) && ly == h - 1) {
                        // Open-top structures leave the whole top layer unconstrained (no roof).
                        continue;
                    }
                    int ox = lx - w / 2;
                    cursor.set(origin.getX() + right.getStepX() * ox + facing.getStepX() * lz,
                            origin.getY() + ly,
                            origin.getZ() + right.getStepZ() * ox + facing.getStepZ() * lz);
                    BlockPos pos = cursor.immutable();
                    BlockState state = level.getBlockState(pos);
                    Block block = state.getBlock();
                    String id = path(block);
                    boolean isShell = lx == 0 || lx == w - 1 || ly == 0 || ly == h - 1 || lz == 0 || lz == d - 1;

                    if (lx == w / 2 && ly == 0 && lz == 0) {
                        if (!(block instanceof ControllerBlock cb) || cb.type() != type) {
                            if (firstProblem == null) {
                                firstProblem = Reason.text("gui.ad_astra_dyson.reason.controller_position");
                            }
                        }
                        controllers++;
                        continue;
                    }
                    if (block instanceof ControllerBlock) {
                        controllers++;
                    }
                    if (isShell) {
                        boolean allowed = type.casing.contains(id)
                                || type.shellExtras.contains(id)
                                || block instanceof HatchBlock
                                || block instanceof ControllerBlock;
                        if (!allowed) {
                            if (firstProblem == null) {
                                firstProblem = Reason.of("gui.ad_astra_dyson.reason.casing",
                                        block.getName(), Component.literal(pos.toShortString()));
                            }
                        }
                    } else if (!state.isAir()) {
                        boolean allowed = type.casing.contains(id) || type.interiorAllowed.contains(id)
                                || block instanceof HatchBlock;
                        if (!allowed) {
                            if (firstProblem == null) {
                                firstProblem = Reason.of("gui.ad_astra_dyson.reason.interior",
                                        block.getName(), Component.literal(pos.toShortString()));
                            }
                        }
                    }
                    counts.merge(id, 1, Integer::sum);
                    if (block instanceof HatchBlock hatch) {
                        hatches.computeIfAbsent(hatch.kind(), k -> new ArrayList<>()).add(pos);
                        counts.merge("hatch:" + hatch.kind().name(), 1, Integer::sum);
                    }
                }
            }
        }
        if (controllers != 1 && firstProblem == null) {
            firstProblem = Reason.text("gui.ad_astra_dyson.reason.multiple_controllers");
        }
        for (Map.Entry<String, Integer> req : type.requiredCounts.entrySet()) {
            int have = counts.getOrDefault(req.getKey(), 0);
            if (have < req.getValue() && firstProblem == null) {
                firstProblem = Reason.of("gui.ad_astra_dyson.reason.missing_part",
                        Component.literal(req.getKey()), Component.literal(String.valueOf(have)),
                        Component.literal(String.valueOf(req.getValue())));
            }
        }
        for (Map.Entry<HatchKind, Integer> req : type.requiredHatchCounts().entrySet()) {
            int have = hatches.getOrDefault(req.getKey(), List.of()).size();
            if (have < req.getValue() && firstProblem == null) {
                firstProblem = Reason.of("gui.ad_astra_dyson.reason.missing_hatch",
                        Component.literal(req.getKey().blockId), Component.literal(String.valueOf(have)),
                        Component.literal(String.valueOf(req.getValue())));
            }
        }
        if (firstProblem != null) {
            return new Match(false, firstProblem, hatches);
        }
        return new Match(true, Reason.NONE, hatches);
    }
}
