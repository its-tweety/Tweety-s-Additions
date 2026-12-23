package com.tweetysadditions.feature.movingcompany;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Isolated bootstrap for the optional MineColonies Moving Company feature.
 * Only loaded when MineColonies is installed.
 */
public final class MovingCompanyModule
{
    private MovingCompanyModule()
    {
    }

    public static void init()
    {
        NeoForge.EVENT_BUS.addListener(MovingCompanyModule::onRegisterCommands);
    }

    private static void onRegisterCommands(final RegisterCommandsEvent event)
    {
        MovingCompanyCommand.register(event.getDispatcher());
    }
}
