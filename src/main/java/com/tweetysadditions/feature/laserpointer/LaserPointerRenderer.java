package com.tweetysadditions.feature.laserpointer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tweetysadditions.config.TweetysConfig;
import com.tweetysadditions.feature.laserpointer.LaserRaycast.LaserHit;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Renders glowing red laser beams and impact dots in 3D world space for every player
 * currently holding right-click with a {@link LaserPointerItem}.
 */
public final class LaserPointerRenderer
{
    private static final float OUTER_BEAM_RADIUS = 0.032F;
    private static final float INNER_BEAM_RADIUS = 0.011F;

    private LaserPointerRenderer()
    {
    }

    public static void onRenderLevelStage(final RenderLevelStageEvent event)
    {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
        {
            return;
        }

        final Minecraft mc = Minecraft.getInstance();
        final Level level = mc.level;
        if (level == null)
        {
            return;
        }

        final Camera camera = event.getCamera();
        final Vec3 cameraPos = camera.getPosition();
        final float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        final double maxRange = TweetysConfig.getLaserMaxRange();

        final PoseStack poseStack = event.getPoseStack();
        final MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = null;
        boolean renderedAny = false;

        for (final Player player : level.players())
        {
            if (player.isSpectator() || !player.isUsingItem())
            {
                continue;
            }
            if (!player.getUseItem().is(LaserPointerModule.LASER_POINTER.get()))
            {
                continue;
            }

            if (consumer == null)
            {
                poseStack.pushPose();
                poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
                consumer = bufferSource.getBuffer(LaserRenderTypes.LASER_BEAM);
            }

            final LaserHit hit = LaserRaycast.raycast(level, player, partialTick, maxRange);
            final boolean isLocalFirstPerson = (player == mc.player) && !camera.isDetached();
            final Vec3 beamStart = computeBeamOrigin(player, hit, isLocalFirstPerson);
            final Vec3 beamEnd = hit.hitPos();

            final Matrix4f matrix = poseStack.last().pose();
            renderLaserBeam(consumer, matrix, beamStart, beamEnd, cameraPos);

            if (hit.hitSomething())
            {
                renderImpactDot(consumer, matrix, beamEnd, hit.direction(), cameraPos);
            }

            renderedAny = true;
        }

        if (renderedAny)
        {
            poseStack.popPose();
            bufferSource.endBatch(LaserRenderTypes.LASER_BEAM);
        }
    }

    private static Vec3 computeBeamOrigin(final Player player, final LaserHit hit, final boolean firstPerson)
    {
        final Vec3 look = hit.direction();
        final Vec3 worldUp = Math.abs(look.y) > 0.98 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        final Vec3 right = look.cross(worldUp).normalize();
        final Vec3 up = right.cross(look).normalize();

        final boolean usingRightHand = (player.getUsedItemHand() == InteractionHand.MAIN_HAND)
            == (player.getMainArm() == HumanoidArm.RIGHT);
        final double sideSign = usingRightHand ? 1.0 : -1.0;

        // Avoid shooting backward if the player is pressed right up against a wall.
        final double forwardOffset = Math.min(firstPerson ? 0.35 : 0.45, Math.max(0.05, hit.distance() * 0.4));
        final double sideOffset = (firstPerson ? 0.19 : 0.28) * sideSign;
        final double downOffset = firstPerson ? -0.14 : -0.20;

        return hit.eyeOrigin()
            .add(right.scale(sideOffset))
            .add(up.scale(downOffset))
            .add(look.scale(forwardOffset));
    }

    private static void renderLaserBeam(
        final VertexConsumer consumer,
        final Matrix4f matrix,
        final Vec3 start,
        final Vec3 end,
        final Vec3 cameraPos)
    {
        final Vec3 delta = end.subtract(start);
        final double lengthSq = delta.lengthSqr();
        if (lengthSq < 1.0E-6)
        {
            return;
        }

        final Vec3 dir = delta.normalize();
        final Vec3 refUp = Math.abs(dir.y) > 0.98 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        final Vec3 perpA = dir.cross(refUp).normalize();
        final Vec3 perpB = dir.cross(perpA).normalize();

        // Camera-facing ribbon vector for consistent thickness from any vantage point
        final Vec3 mid = start.add(end).scale(0.5);
        final Vec3 toCam = cameraPos.subtract(mid);
        final Vec3 camCross = dir.cross(toCam);
        final Vec3 perpCam = camCross.lengthSqr() > 1.0E-6 ? camCross.normalize() : perpA;

        // Outer soft red glow (two crossed planes + camera-facing plane)
        drawBeamQuad(consumer, matrix, start, end, perpA, OUTER_BEAM_RADIUS, 255, 16, 16, 120);
        drawBeamQuad(consumer, matrix, start, end, perpB, OUTER_BEAM_RADIUS, 255, 16, 16, 120);
        drawBeamQuad(consumer, matrix, start, end, perpCam, OUTER_BEAM_RADIUS * 1.15F, 255, 24, 24, 95);

        // Bright inner laser core
        drawBeamQuad(consumer, matrix, start, end, perpA, INNER_BEAM_RADIUS, 255, 130, 130, 235);
        drawBeamQuad(consumer, matrix, start, end, perpB, INNER_BEAM_RADIUS, 255, 130, 130, 235);
        drawBeamQuad(consumer, matrix, start, end, perpCam, INNER_BEAM_RADIUS, 255, 180, 180, 245);
    }

    private static void renderImpactDot(
        final VertexConsumer consumer,
        final Matrix4f matrix,
        final Vec3 hitPos,
        final Vec3 rayDir,
        final Vec3 cameraPos)
    {
        // Pull back slightly along the ray to prevent z-fighting with the hit block face.
        final Vec3 dotPos = hitPos.subtract(rayDir.scale(0.025));
        final Vec3 toCamera = cameraPos.subtract(dotPos);
        final double distToCam = toCamera.length();
        if (distToCam < 1.0E-4)
        {
            return;
        }

        final Vec3 forward = toCamera.scale(1.0 / distToCam);
        final Vec3 refUp = Math.abs(forward.y) > 0.98 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        final Vec3 right = refUp.cross(forward).normalize();
        final Vec3 up = forward.cross(right).normalize();

        // Gently scale dot size with viewing distance so it stays visible even 100+ blocks away.
        final float baseRadius = (float) Math.max(0.055, Math.min(0.65, 0.055 + distToCam * 0.0045));

        drawBillboardQuad(consumer, matrix, dotPos, right, up, baseRadius * 2.1F, 255, 12, 12, 105);
        drawBillboardQuad(consumer, matrix, dotPos, right, up, baseRadius, 255, 70, 70, 235);
        drawBillboardQuad(consumer, matrix, dotPos, right, up, baseRadius * 0.45F, 255, 220, 220, 255);
    }

    private static void drawBeamQuad(
        final VertexConsumer consumer,
        final Matrix4f matrix,
        final Vec3 start,
        final Vec3 end,
        final Vec3 halfAxis,
        final float radius,
        final int r,
        final int g,
        final int b,
        final int a)
    {
        final double ox = halfAxis.x * radius;
        final double oy = halfAxis.y * radius;
        final double oz = halfAxis.z * radius;

        consumer.addVertex(matrix, (float) (start.x - ox), (float) (start.y - oy), (float) (start.z - oz)).setColor(r, g, b, a);
        consumer.addVertex(matrix, (float) (start.x + ox), (float) (start.y + oy), (float) (start.z + oz)).setColor(r, g, b, a);
        consumer.addVertex(matrix, (float) (end.x + ox), (float) (end.y + oy), (float) (end.z + oz)).setColor(r, g, b, a);
        consumer.addVertex(matrix, (float) (end.x - ox), (float) (end.y - oy), (float) (end.z - oz)).setColor(r, g, b, a);
    }

    private static void drawBillboardQuad(
        final VertexConsumer consumer,
        final Matrix4f matrix,
        final Vec3 center,
        final Vec3 right,
        final Vec3 up,
        final float radius,
        final int r,
        final int g,
        final int b,
        final int a)
    {
        final double rx = right.x * radius;
        final double ry = right.y * radius;
        final double rz = right.z * radius;
        final double ux = up.x * radius;
        final double uy = up.y * radius;
        final double uz = up.z * radius;

        consumer.addVertex(matrix, (float) (center.x - rx - ux), (float) (center.y - ry - uy), (float) (center.z - rz - uz)).setColor(r, g, b, a);
        consumer.addVertex(matrix, (float) (center.x + rx - ux), (float) (center.y + ry - uy), (float) (center.z + rz - uz)).setColor(r, g, b, a);
        consumer.addVertex(matrix, (float) (center.x + rx + ux), (float) (center.y + ry + uy), (float) (center.z + rz + uz)).setColor(r, g, b, a);
        consumer.addVertex(matrix, (float) (center.x - rx + ux), (float) (center.y - ry + uy), (float) (center.z - rz + uz)).setColor(r, g, b, a);
    }

    /**
     * Fullbright additive double-sided RenderType with depth testing enabled and depth writes disabled,
     * so layered laser cores/glows blend smoothly and clip accurately behind solid terrain.
     */
    private static final class LaserRenderTypes extends RenderType
    {
        private static final RenderType LASER_BEAM = RenderType.create(
            "tweetys_additions_laser_beam",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            1536,
            false,
            true,
            CompositeState.builder()
                .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                .setCullState(RenderStateShard.NO_CULL)
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .createCompositeState(false)
        );

        private LaserRenderTypes(
            final String name,
            final VertexFormat format,
            final VertexFormat.Mode mode,
            final int bufferSize,
            final boolean affectsCrumbling,
            final boolean sortOnUpload,
            final Runnable setupState,
            final Runnable clearState)
        {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
        }
    }
}
