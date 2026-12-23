package com.tweetysadditions.feature.laserpointer;

import com.tweetysadditions.TweetysAdditionsMod;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the Laser Pointer item and adds it to the Tools & Utilities creative tab.
 */
public final class LaserPointerModule
{
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TweetysAdditionsMod.MOD_ID);

    public static final DeferredItem<LaserPointerItem> LASER_POINTER = ITEMS.register(
        "laser_pointer",
        () -> new LaserPointerItem(new Item.Properties().stacksTo(1))
    );

    private LaserPointerModule()
    {
    }

    public static void init(final IEventBus modEventBus)
    {
        ITEMS.register(modEventBus);
        modEventBus.addListener(LaserPointerModule::onBuildCreativeTab);
    }

    private static void onBuildCreativeTab(final BuildCreativeModeTabContentsEvent event)
    {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
        {
            event.accept(LASER_POINTER.get());
        }
    }
}
