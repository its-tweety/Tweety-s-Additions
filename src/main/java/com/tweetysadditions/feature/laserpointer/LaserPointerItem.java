package com.tweetysadditions.feature.laserpointer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Craftable Laser Pointer tool.
 *
 * <p>Holding right-click activates a visible red laser beam toward the aimed block or entity.
 * Uses vanilla {@code startUsingItem} state synchronization so all tracking clients render
 * the beam without requiring custom network packets.</p>
 */
public class LaserPointerItem extends Item
{
    public static final int MAX_USE_DURATION = 72_000;

    public LaserPointerItem(final Properties properties)
    {
        super(properties);
    }

    @Override
    public int getUseDuration(final ItemStack stack, final LivingEntity entity)
    {
        return MAX_USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(final ItemStack stack)
    {
        // Raises the arm straight forward in third-person without triggering spyglass FOV zoom/vignette
        // (because we do NOT advertise ItemAbilities.SPYGLASS_SCOPE).
        return UseAnim.SPYGLASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand)
    {
        player.playSound(SoundEvents.LEVER_CLICK, 0.35F, 1.85F);
        player.awardStat(Stats.ITEM_USED.get(this));
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public void releaseUsing(final ItemStack stack, final Level level, final LivingEntity entity, final int timeLeft)
    {
        entity.playSound(SoundEvents.LEVER_CLICK, 0.25F, 1.4F);
    }

    @Override
    public ItemStack finishUsingItem(final ItemStack stack, final Level level, final LivingEntity entity)
    {
        entity.playSound(SoundEvents.LEVER_CLICK, 0.25F, 1.4F);
        return stack;
    }

    @Override
    public void appendHoverText(
        final ItemStack stack,
        final TooltipContext context,
        final List<Component> tooltipComponents,
        final TooltipFlag tooltipFlag)
    {
        tooltipComponents.add(
            Component.translatable("tooltip.tweetys_additions.laser_pointer").withStyle(ChatFormatting.GRAY)
        );
    }
}
