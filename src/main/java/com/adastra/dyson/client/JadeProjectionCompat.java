package com.adastra.dyson.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import snownee.jade.api.IWailaClientRegistration;

/**
 * Jade (玉) integration: when the crosshair points at a projected ghost block, the HUD describes
 * that ghost block instead of the real block behind it.
 *
 * <p>Only referenced from the Jade plugin class, so it is never loaded when Jade is absent.</p>
 */
public final class JadeProjectionCompat {
    private JadeProjectionCompat() {
    }

    public static void register(IWailaClientRegistration registration) {
        registration.addRayTraceCallback(100, (target, accessor, originalAccessor) -> {
            ProjectionRenderer.GhostHit ghost = ProjectionRenderer.targetedGhost();
            if (ghost == null) {
                return accessor;
            }
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || mc.level == null) {
                return accessor;
            }
            Vec3 eye = player.getEyePosition(1.0F);
            double ghostDist = ghost.location().distanceToSqr(eye);
            double realDist = realHitDistanceSqr(target, eye);
            if (ghostDist > realDist + 1.0E-3) {
                return accessor;
            }
            BlockHitResult hit = new BlockHitResult(ghost.location(), ghost.side(), ghost.pos(), false);
            return registration.blockAccessor()
                    .level(mc.level)
                    .player(player)
                    .blockState(ghost.state())
                    .hit(hit)
                    .build();
        });
    }

    private static double realHitDistanceSqr(HitResult target, Vec3 eye) {
        if (target == null || target.getType() == HitResult.Type.MISS || target.getLocation() == null) {
            return Double.MAX_VALUE;
        }
        return target.getLocation().distanceToSqr(eye);
    }
}
