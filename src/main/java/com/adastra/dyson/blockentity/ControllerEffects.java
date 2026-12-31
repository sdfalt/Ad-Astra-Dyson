package com.adastra.dyson.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Short sound + particle cues for multiblock controller actions. All effects are played
 * server-side at the structure so nearby players hear and see them; they are purely cosmetic and
 * never affect the machine state.
 */
final class ControllerEffects {
    /** Horizontal radius (blocks) around a launch pad / station module that receives its particles. */
    private static final double EFFECT_RANGE = 128.0;

    private ControllerEffects() {
    }

    /**
     * Sends a particle burst to every player around {@code center}, whatever the particle's height.
     * Vanilla {@code ServerLevel#sendParticles} only reaches players within 32 blocks of the
     * particle position, so the trail of a rocket climbing towards ~98 blocks vanished above
     * ~32 blocks; sending the packet to each nearby player directly keeps the whole ascent visible.
     */
    static void sendParticlesAround(ServerLevel level, BlockPos center, ParticleOptions type,
                                    double x, double y, double z, int count,
                                    double dx, double dy, double dz, double speed) {
        for (ServerPlayer player : level.players()) {
            double ox = player.getX() - (center.getX() + 0.5);
            double oz = player.getZ() - (center.getZ() + 0.5);
            if (ox * ox + oz * oz <= EFFECT_RANGE * EFFECT_RANGE) {
                level.sendParticles(player, type, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    /** Assembler (frame / sail / launch vehicle) finished a craft. */
    static void assemblerComplete(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos pos = controller.getBlockPos();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.5F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 0.1, z, 8, 0.35, 0.25, 0.35, 0.02);
    }

    /** Deconstructor finished breaking a module back into materials. */
    static void deconstructorComplete(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos pos = controller.getBlockPos();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6F, 0.8F);
        level.sendParticles(ParticleTypes.CRIT, x, y + 0.2, z, 10, 0.35, 0.25, 0.35, 0.05);
    }

    /** Fuel synthesis tower finished a batch of rocket fuel. */
    static void fuelTowerComplete(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos pos = controller.getBlockPos();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.5F, 1.3F);
        level.sendParticles(ParticleTypes.CLOUD, x, y + 0.3, z, 6, 0.3, 0.2, 0.3, 0.01);
    }

    /** Launch matrix deployed a payload module into the Dyson ring. */
    static void launchMatrixDeploy(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos pos = controller.getBlockPos();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.5;
        double z = pos.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 0.5F, 1.7F);
        level.sendParticles(ParticleTypes.END_ROD, x, y, z, 12, 0.3, 0.4, 0.3, 0.04);
        level.sendParticles(ParticleTypes.FIREWORK, x, y + 0.5, z, 6, 0.25, 0.25, 0.25, 0.05);
    }

    /** Turntable was commanded to a new output side. */
    static void turntableTurn(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos center = controller.turntableCenter();
        double x = center.getX() + 0.5;
        double y = center.getY() + 1.25;
        double z = center.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6F, 1.4F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 12, 1.6, 0.05, 1.6, 0.02);
    }
}
