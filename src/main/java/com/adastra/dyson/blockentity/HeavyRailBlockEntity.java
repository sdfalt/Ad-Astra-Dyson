package com.adastra.dyson.blockentity;

import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.util.PayloadHolder;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 3x3x1 heavy-load track segment. Payload modules are physical entities that travel along rails and
 * turntables; the block entity only converts a payload item dropped onto the track into an entity.
 */
public class HeavyRailBlockEntity extends BlockEntity {
    /** Payload item saved by older versions; spawned as an entity on the first tick. */
    private ItemStack legacyPayload = ItemStack.EMPTY;

    public HeavyRailBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HEAVY_RAIL.get(), pos, state);
    }

    public void serverTick() {
        if (level instanceof ServerLevel serverLevel && !legacyPayload.isEmpty()) {
            if (PayloadRouting.spawnOnNode(serverLevel, worldPosition, legacyPayload) != null) {
                legacyPayload = ItemStack.EMPTY;
                setChanged();
            }
        }
    }

    public void onPlayerUse(ServerPlayer player, ItemStack held) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!held.isEmpty()) {
            if (!PayloadHolder.isPayload(held)) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rail.only_payload"), true);
                return;
            }
            if (PayloadRouting.isNodeOccupied(serverLevel, worldPosition)) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rail.occupied"), true);
                return;
            }
            if (PayloadRouting.spawnOnNode(serverLevel, worldPosition, held.copyWithCount(1)) != null) {
                held.shrink(1);
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rail.loaded"), true);
                ControllerBlockEntity beside = TurntableRouting.turntableBeside(serverLevel, worldPosition);
                if (beside != null && !TurntableRouting.railPointsInto(serverLevel, worldPosition, beside)) {
                    player.displayClientMessage(
                            Component.translatable("message.ad_astra_dyson.turntable.belt_away"), true);
                }
            }
        } else {
            player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rail.empty"), true);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!legacyPayload.isEmpty()) {
            tag.put("Payload", legacyPayload.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        legacyPayload = tag.contains("Payload") ? ItemStack.parseOptional(registries, tag.getCompound("Payload")) : ItemStack.EMPTY;
    }
}
