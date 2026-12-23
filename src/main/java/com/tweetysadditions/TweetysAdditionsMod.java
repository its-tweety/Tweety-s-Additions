package com.tweetysadditions;

import com.tweetysadditions.config.TweetysConfig;
import com.tweetysadditions.feature.laserpointer.LaserPointerClient;
import com.tweetysadditions.feature.laserpointer.LaserPointerModule;
import com.tweetysadditions.feature.movingcompany.MovingCompanyModule;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Tweety's Additions — modular container for small quality-of-life features and mod addons.
 *
 * <p>Currently includes:
 * <ul>
 *   <li><b>Laser Pointer:</b> craftable red laser beam tool for pointing at distant blocks and entities.</li>
 *   <li><b>MineColonies Moving Company:</b> optional MineColonies addon (auto-enabled when MineColonies is present)
 *       providing exact global citizen housing optimization on manual command.</li>
 * </ul>
 */
@Mod(TweetysAdditionsMod.MOD_ID)
public final class TweetysAdditionsMod
{
    public static final String MOD_ID = "tweetys_additions";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public TweetysAdditionsMod(final IEventBus modEventBus, final ModContainer modContainer)
    {
        modContainer.registerConfig(ModConfig.Type.SERVER, TweetysConfig.getSpec());
        modEventBus.addListener(TweetysConfig::onConfigLoad);
        modEventBus.addListener(TweetysConfig::onConfigReload);

        // Feature 1: Laser Pointer (always enabled)
        LaserPointerModule.init(modEventBus);
        if (FMLEnvironment.dist == Dist.CLIENT)
        {
            LaserPointerClient.init(modEventBus);
        }

        // Feature 2: MineColonies Moving Company (enabled automatically when MineColonies is loaded)
        if (ModList.get().isLoaded("minecolonies"))
        {
            MovingCompanyModule.init();
            LOGGER.info("Tweety's Additions: MineColonies detected — Moving Company feature enabled.");
        }
        else
        {
            LOGGER.info("Tweety's Additions: MineColonies not installed — Moving Company feature skipped.");
        }
    }
}
