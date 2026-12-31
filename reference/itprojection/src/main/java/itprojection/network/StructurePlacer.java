package itprojection.network;

import blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler;
import blusunrize.immersiveengineering.api.multiblocks.TemplateMultiblock;
import blusunrize.immersiveengineering.api.utils.DirectionUtils;
import itprojection.Reference;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public final class StructurePlacer {
    private static final int MAX_CELLS = 20000;

    private StructurePlacer() {
    }

    public static void place(Player player, String multiblockName, BlockPos origin, Direction facing) {
        if (player == null || !player.isCreative()) {
            return;
        }
        Level level = player.level();
        if (level.isClientSide) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(multiblockName);
        if (id == null) {
            return;
        }
        if (!(MultiblockHandler.getByUniqueName(id) instanceof TemplateMultiblock template)) {
            return;
        }
        Rotation rotation = DirectionUtils.getRotationBetweenFacings(Direction.NORTH, facing.getOpposite());
        if (rotation == null) {
            return;
        }
        List<StructureBlockInfo> cells = template.getTemplate(level).blocksWithoutAir();
        if (cells.isEmpty() || cells.size() > MAX_CELLS) {
            return;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        int placed = 0;
        for (StructureBlockInfo info : cells) {
            BlockPos worldPos = origin.offset(StructureTemplate.calculateRelativePosition(settings, info.pos()));
            BlockState state = info.state().rotate(rotation);
            level.setBlock(worldPos, state, 2);
            placed++;
        }
        Reference.LOGGER.debug("Placed {} blocks of {} at {}", placed, multiblockName, origin);
    }
}
