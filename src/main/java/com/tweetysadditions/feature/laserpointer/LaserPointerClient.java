package com.tweetysadditions.feature.laserpointer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client-only bootstrap for the Laser Pointer renderer.
 * Never referenced on dedicated servers.
 */
public final class LaserPointerClient
{
    private LaserPointerClient()
    {
    }

    public static void init(final IEventBus modEventBus)
    {
        NeoForge.EVENT_BUS.addListener(LaserPointerRenderer::onRenderLevelStage);
    }
}
