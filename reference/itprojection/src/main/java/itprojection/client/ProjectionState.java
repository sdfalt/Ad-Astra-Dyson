package itprojection.client;

import blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler.IMultiblock;
import blusunrize.immersiveengineering.api.multiblocks.TemplateMultiblock;
import blusunrize.immersiveengineering.api.utils.DirectionUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public final class ProjectionState {
    private static TemplateMultiblock selected;
    private static String selectedName;
    private static Mode mode = Mode.PROJECT;

    private ProjectionState() {
    }

    public static Mode mode() {
        return mode;
    }

    public static void setMode(Mode newMode) {
        mode = newMode;
    }

    public static TemplateMultiblock selected() {
        return selected;
    }

    public static String selectedName() {
        return selectedName;
    }

    public static void select(TemplateMultiblock template, String name) {
        selected = template;
        selectedName = name;
    }

    public static void clear() {
        selected = null;
        selectedName = null;
    }

    public static TemplateMultiblock asTemplate(IMultiblock multiblock) {
        return multiblock instanceof TemplateMultiblock template ? template : null;
    }

    public static BlockPos anchor(HitResult hit, Direction facing) {
        return hit instanceof BlockHitResult blockHit && hit.getType() == Type.BLOCK
                ? blockHit.getBlockPos().relative(blockHit.getDirection())
                : null;
    }

    public static BlockPos triggerCellAt(BlockPos anchorOrigin, Direction facing) {
        if (selected == null) {
            return anchorOrigin;
        }
        Rotation rotation = DirectionUtils.getRotationBetweenFacings(Direction.NORTH, facing.getOpposite());
        if (rotation == null) {
            return anchorOrigin;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        return anchorOrigin.offset(StructureTemplate.calculateRelativePosition(settings, selected.getTriggerOffset()));
    }

    public static List<BlockPos> cells(Level level, BlockPos anchorOrigin, Direction facing) {
        if (selected == null) {
            return List.of();
        }
        Rotation rotation = DirectionUtils.getRotationBetweenFacings(Direction.NORTH, facing.getOpposite());
        if (rotation == null) {
            return List.of();
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        List<BlockPos> cells = new ArrayList<>();
        for (StructureBlockInfo info : selected.getTemplate(level).blocksWithoutAir()) {
            cells.add(anchorOrigin.offset(StructureTemplate.calculateRelativePosition(settings, info.pos())));
        }
        return cells;
    }

    public static Direction facingFrom(Vec3 look) {
        return Direction.getNearest(look.x, look.y, look.z);
    }

    public static List<PlannedBlock> plan(Level level, BlockPos anchorOrigin, Direction facing) {
        if (selected == null) {
            return List.of();
        }
        Rotation rotation = DirectionUtils.getRotationBetweenFacings(Direction.NORTH, facing.getOpposite());
        if (rotation == null) {
            return List.of();
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        List<PlannedBlock> plan = new ArrayList<>();
        for (StructureBlockInfo info : selected.getTemplate(level).blocksWithoutAir()) {
            BlockPos pos = anchorOrigin.offset(StructureTemplate.calculateRelativePosition(settings, info.pos()));
            plan.add(new PlannedBlock(pos, info.state().rotate(rotation), pos.getY() - anchorOrigin.getY()));
        }
        return plan;
    }

    public static BlockState expectedState(Level level, BlockPos anchorOrigin, Direction facing, BlockPos cell) {
        if (selected == null) {
            return null;
        }
        Rotation rotation = DirectionUtils.getRotationBetweenFacings(Direction.NORTH, facing.getOpposite());
        if (rotation == null) {
            return null;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        for (StructureBlockInfo info : selected.getTemplate(level).blocksWithoutAir()) {
            BlockPos worldPos = anchorOrigin.offset(StructureTemplate.calculateRelativePosition(settings, info.pos()));
            if (worldPos.equals(cell)) {
                return info.state().rotate(rotation);
            }
        }
        return null;
    }

    public enum Mode {
        PROJECT,
        PLACE
    }

    public record PlannedBlock(BlockPos pos, BlockState state, int layer) {
    }
}
