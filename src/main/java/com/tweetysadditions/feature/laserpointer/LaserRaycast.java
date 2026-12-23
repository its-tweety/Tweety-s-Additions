package com.tweetysadditions.feature.laserpointer;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Long-range visual raycast utility for the Laser Pointer (blocks + pickable entities).
 */
public final class LaserRaycast
{
    public record LaserHit(
        Vec3 eyeOrigin,
        Vec3 direction,
        Vec3 hitPos,
        boolean hitSomething,
        double distance
    )
    {
    }

    private LaserRaycast()
    {
    }

    public static LaserHit raycast(final Level level, final Player player, final float partialTick, final double maxRange)
    {
        final Vec3 eyeOrigin = player.getEyePosition(partialTick);
        final Vec3 rawDir = player.getViewVector(partialTick);
        final Vec3 direction = rawDir.lengthSqr() > 1.0E-8 ? rawDir.normalize() : new Vec3(0.0, 0.0, 1.0);
        final Vec3 maxEnd = eyeOrigin.add(direction.scale(maxRange));

        final BlockHitResult blockHit = level.clip(new ClipContext(
            eyeOrigin,
            maxEnd,
            ClipContext.Block.VISUAL,
            ClipContext.Fluid.NONE,
            player
        ));

        final Vec3 blockEnd = blockHit.getLocation();
        final double blockDistSqr = eyeOrigin.distanceToSqr(blockEnd);

        final AABB searchBox = new AABB(eyeOrigin, blockEnd).inflate(1.0);
        final EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
            level,
            player,
            eyeOrigin,
            blockEnd,
            searchBox,
            entity -> !entity.isSpectator() && entity.isPickable(),
            0.0F
        );

        if (entityHit != null)
        {
            final Vec3 entityPos = entityHit.getLocation();
            final double entityDistSqr = eyeOrigin.distanceToSqr(entityPos);
            if (entityDistSqr <= blockDistSqr)
            {
                return new LaserHit(eyeOrigin, direction, entityPos, true, Math.sqrt(entityDistSqr));
            }
        }

        final boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
        return new LaserHit(eyeOrigin, direction, blockEnd, hitBlock, Math.sqrt(blockDistSqr));
    }
}
