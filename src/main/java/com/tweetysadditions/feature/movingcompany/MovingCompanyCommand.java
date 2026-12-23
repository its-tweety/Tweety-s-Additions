package com.tweetysadditions.feature.movingcompany;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.IPermissions;
import com.minecolonies.api.colony.permissions.Rank;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.ApplyResult;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.CitizenPlan;
import com.tweetysadditions.i18n.Language;
import com.tweetysadditions.i18n.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Server-side Brigadier commands for the Moving Company feature:
 * <ul>
 *   <li>{@code /movingcompany preview [colonyId]}</li>
 *   <li>{@code /movingcompany apply [forceManual]}</li>
 *   <li>{@code /movingcompany apply <colonyId> [forceManual]}</li>
 * </ul>
 * Also registered under the short alias {@code /mcmc}.
 */
public final class MovingCompanyCommand
{
    private static final int MAX_PREVIEW_HIGHLIGHTS = 8;
    private static final int MAX_HOMELESS_LISTED = 10;

    private MovingCompanyCommand()
    {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher)
    {
        dispatcher.register(buildCommandTree("movingcompany"));
        dispatcher.register(buildCommandTree("mcmc"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildCommandTree(final String rootName)
    {
        return Commands.literal(rootName)
            .then(Commands.literal("preview")
                .executes(ctx -> executePreview(ctx.getSource(), null))
                .then(Commands.argument("colonyId", IntegerArgumentType.integer(1))
                    .requires(MovingCompanyCommand::isServerOp)
                    .executes(ctx -> executePreview(
                        ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "colonyId")
                    ))
                )
            )
            .then(Commands.literal("apply")
                .executes(ctx -> executeApply(ctx.getSource(), null, false))
                .then(Commands.literal("forceManual")
                    .executes(ctx -> executeApply(ctx.getSource(), null, true))
                )
                .then(Commands.argument("colonyId", IntegerArgumentType.integer(1))
                    .requires(MovingCompanyCommand::isServerOp)
                    .executes(ctx -> executeApply(
                        ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "colonyId"),
                        false
                    ))
                    .then(Commands.literal("forceManual")
                        .executes(ctx -> executeApply(
                            ctx.getSource(),
                            IntegerArgumentType.getInteger(ctx, "colonyId"),
                            true
                        ))
                    )
                )
            );
    }

    private static int executePreview(final CommandSourceStack source, @Nullable final Integer explicitColonyId)
    {
        final Language lang = Messages.currentLanguage();
        final IColony colony = resolveAuthorizedColony(source, explicitColonyId, lang);
        if (colony == null)
        {
            return 0;
        }

        final OptimizationPlan plan = HousingOptimizer.computePlan(colony);
        sendPreviewReport(source, plan, lang);
        return 1;
    }

    private static int executeApply(
        final CommandSourceStack source,
        @Nullable final Integer explicitColonyId,
        final boolean forceManual)
    {
        final Language lang = Messages.currentLanguage();
        final IColony colony = resolveAuthorizedColony(source, explicitColonyId, lang);
        if (colony == null)
        {
            return 0;
        }

        if (HousingOptimizer.isAutoHousingMode(colony) && !forceManual)
        {
            final String forceCmd = explicitColonyId != null
                ? "/movingcompany apply " + explicitColonyId + " forceManual"
                : "/movingcompany apply forceManual";
            source.sendFailure(Component.literal(
                Messages.errAutoHousingBlocked(lang, colony.getName(), colony.getID(), forceCmd)
            ));
            return 0;
        }

        final OptimizationPlan plan = HousingOptimizer.computePlan(colony);
        final ServerPlayer actor = source.getEntity() instanceof final ServerPlayer player ? player : null;
        final ApplyResult result = HousingOptimizer.applyPlan(colony, plan, forceManual, actor);
        sendApplyReport(source, result, lang);
        return 1;
    }

    @Nullable
    private static IColony resolveAuthorizedColony(
        final CommandSourceStack source,
        @Nullable final Integer explicitColonyId,
        final Language lang)
    {
        final boolean isOp = isServerOp(source);
        final ServerPlayer player = source.getEntity() instanceof final ServerPlayer sp ? sp : null;

        if (explicitColonyId != null)
        {
            if (!isOp)
            {
                source.sendFailure(Component.literal(Messages.errOnlyOpsCanSpecifyColonyId(lang)));
                return null;
            }
            final IColony colony = findColonyById(source.getLevel(), explicitColonyId);
            if (colony == null)
            {
                source.sendFailure(Component.literal(Messages.errColonyNotFound(lang, explicitColonyId)));
                return null;
            }
            return colony;
        }

        if (player == null)
        {
            source.sendFailure(Component.literal(Messages.errConsoleRequiresColonyId(lang)));
            return null;
        }

        final IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(player.level(), player.blockPosition());
        if (colony == null)
        {
            source.sendFailure(Component.literal(Messages.errNotInsideColony(lang)));
            return null;
        }

        if (!isOp && !isOwnerOrOfficer(colony, player))
        {
            source.sendFailure(Component.literal(Messages.errPermissionDenied(lang, colony.getName())));
            return null;
        }

        return colony;
    }

    @Nullable
    private static IColony findColonyById(final ServerLevel currentLevel, final int colonyId)
    {
        final IColony inCurrentWorld = IColonyManager.getInstance().getColonyByWorld(colonyId, currentLevel);
        if (inCurrentWorld != null)
        {
            return inCurrentWorld;
        }
        for (final IColony candidate : IColonyManager.getInstance().getAllColonies())
        {
            if (candidate.getID() == colonyId)
            {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isServerOp(final CommandSourceStack source)
    {
        return source.hasPermission(2);
    }

    private static boolean isOwnerOrOfficer(final IColony colony, final ServerPlayer player)
    {
        final IPermissions perms = colony.getPermissions();
        final Rank rank = perms.getRank(player);
        if (rank == null)
        {
            return false;
        }
        return rank.isColonyManager()
            || rank.equals(perms.getRankOwner())
            || rank.equals(perms.getRankOfficer());
    }

    private static void sendPreviewReport(final CommandSourceStack source, final OptimizationPlan plan, final Language lang)
    {
        source.sendSuccess(() -> header(Messages.previewHeader(lang, plan.colonyName(), plan.colonyId())), false);

        final String modeLabel = plan.colonyAutoHousingMode()
            ? Messages.valueHousingModeAuto(lang)
            : Messages.valueHousingModeManual(lang);
        source.sendSuccess(() -> line(
            Messages.labelHousingMode(lang),
            modeLabel,
            plan.colonyAutoHousingMode() ? ChatFormatting.YELLOW : ChatFormatting.GREEN
        ), false);

        source.sendSuccess(() -> Component.literal(
            Messages.citizensBreakdown(
                lang,
                plan.totalEligibleCitizens(),
                plan.eligibleWorkers(),
                plan.eligiblePupils(),
                plan.eligibleUnemployedAdults(),
                plan.eligibleNonPupilChildren(),
                plan.excludedGuardsAndWorkAtHome(),
                plan.excludedLockedResidents()
            )
        ).withStyle(ChatFormatting.GRAY), false);

        source.sendSuccess(() -> line(
            Messages.labelAvailableBeds(lang),
            Messages.availableBedsValue(
                lang,
                plan.totalAvailableBeds(),
                plan.totalHousingBuildings(),
                plan.lockedHousingModules(),
                plan.lockedBedsSkipped()
            ),
            ChatFormatting.AQUA
        ), false);

        source.sendSuccess(() -> line(
            Messages.labelCitizensToMove(lang),
            String.valueOf(plan.moves().size()),
            plan.moves().isEmpty() ? ChatFormatting.GREEN : ChatFormatting.GOLD
        ), false);

        sendWeightedDistanceLine(source, plan, lang);

        if (plan.autoOverrideHousingModules() > 0)
        {
            source.sendSuccess(() -> Component.literal(
                Messages.noteAutoOverrideHouses(lang, plan.autoOverrideHousingModules())
            ).withStyle(ChatFormatting.YELLOW), false);
        }

        final List<CitizenPlan> highlights = plan.moves().stream()
            .filter(CitizenPlan::isWeighted)
            .sorted(Comparator
                .comparingDouble((CitizenPlan cp) -> cp.currentHomePos() == null ? Double.MAX_VALUE : cp.weightedDistanceDelta())
                .reversed())
            .limit(MAX_PREVIEW_HIGHLIGHTS)
            .toList();

        if (!highlights.isEmpty())
        {
            source.sendSuccess(() -> Component.literal(Messages.topMovesHeader(lang)).withStyle(ChatFormatting.GOLD), false);
            for (final CitizenPlan cp : highlights)
            {
                source.sendSuccess(() -> formatMoveHighlight(cp, lang), false);
            }
            final int remainingMoves = plan.moves().size() - highlights.size();
            if (remainingMoves > 0)
            {
                source.sendSuccess(() -> Component.literal(
                    Messages.moreMovesFooter(lang, remainingMoves)
                ).withStyle(ChatFormatting.DARK_GRAY), false);
            }
        }
        else if (!plan.moves().isEmpty())
        {
            source.sendSuccess(() -> Component.literal(
                Messages.fillerOnlyMoves(lang, plan.moves().size())
            ).withStyle(ChatFormatting.GRAY), false);
        }

        sendHomelessWarningIfNeeded(source, plan, true, lang);
        source.sendSuccess(() -> Component.literal(Messages.dryRunFooter(lang)).withStyle(ChatFormatting.DARK_GRAY), false);
    }

    private static void sendApplyReport(final CommandSourceStack source, final ApplyResult result, final Language lang)
    {
        final OptimizationPlan plan = result.plan();
        source.sendSuccess(() -> header(Messages.applyHeader(lang, plan.colonyName(), plan.colonyId())), false);

        if (result.switchedToManual())
        {
            source.sendSuccess(() -> Component.literal(
                Messages.switchedColonyToManual(lang)
            ).withStyle(ChatFormatting.YELLOW), false);
        }

        if (result.housesSwitchedToManual() > 0)
        {
            source.sendSuccess(() -> Component.literal(
                Messages.switchedHousesToManual(lang, result.housesSwitchedToManual(), plan.lockedHousingModules())
            ).withStyle(ChatFormatting.YELLOW), false);
        }
        else if (!result.switchedToManual() && plan.autoOverrideHousingModules() > 0)
        {
            source.sendSuccess(() -> Component.literal(
                Messages.noteAutoOverrideHouses(lang, plan.autoOverrideHousingModules())
            ).withStyle(ChatFormatting.YELLOW), false);
        }

        source.sendSuccess(() -> line(
            Messages.labelCitizensMoved(lang),
            String.valueOf(result.movedCount()),
            ChatFormatting.GREEN
        ), false);

        sendWeightedDistanceLine(source, plan, lang);

        if (plan.lockedHousingModules() > 0)
        {
            source.sendSuccess(() -> Component.literal(
                Messages.respectedLockedHouses(lang, plan.lockedHousingModules(), plan.excludedLockedResidents())
            ).withStyle(ChatFormatting.GRAY), false);
        }

        if (result.failedAssignments() > 0)
        {
            source.sendSuccess(() -> Component.literal(
                Messages.warnFailedAssignments(lang, result.failedAssignments())
            ).withStyle(ChatFormatting.RED), false);
        }

        sendHomelessWarningIfNeeded(source, plan, false, lang);
    }

    private static void sendWeightedDistanceLine(final CommandSourceStack source, final OptimizationPlan plan, final Language lang)
    {
        if (plan.weightedHousedAfter() == 0 && plan.weightedHousedBefore() == 0)
        {
            source.sendSuccess(() -> Component.literal(Messages.weightedDistanceNA(lang)).withStyle(ChatFormatting.GRAY), false);
            return;
        }

        final StringBuilder text = new StringBuilder();
        if (plan.weightedHousedBefore() > 0 && plan.weightedHousedAfter() > 0)
        {
            text.append(Messages.weightedDistanceBeforeAfter(
                lang,
                plan.beforeWeightedAvgDistance(),
                plan.afterWeightedAvgDistance(),
                plan.improvementPercent()
            ));
        }
        else if (plan.weightedHousedAfter() > 0)
        {
            text.append(Messages.weightedDistanceNewlyHoused(lang, plan.afterWeightedAvgDistance()));
        }
        else
        {
            text.append(Messages.weightedDistanceNoBeds(lang, plan.beforeWeightedAvgDistance()));
        }

        if (plan.weightedHomelessBefore() > 0)
        {
            text.append(Messages.previouslyHomelessWorkersSuffix(lang, plan.weightedHomelessBefore()));
        }

        final ChatFormatting color = plan.improvementPercent() > 0.05
            ? ChatFormatting.GREEN
            : (plan.improvementPercent() < -0.05 ? ChatFormatting.YELLOW : ChatFormatting.AQUA);
        source.sendSuccess(() -> line(Messages.labelWeightedAvgDistance(lang), text.toString(), color), false);
    }

    private static void sendHomelessWarningIfNeeded(
        final CommandSourceStack source,
        final OptimizationPlan plan,
        final boolean isPreview,
        final Language lang)
    {
        final List<CitizenPlan> homeless = plan.homelessAfter();
        if (homeless.isEmpty())
        {
            return;
        }

        source.sendSuccess(() -> Component.literal(
            Messages.homelessSummaryHeader(
                lang,
                isPreview,
                homeless.size(),
                plan.totalAvailableBeds(),
                plan.totalEligibleCitizens()
            )
        ).withStyle(ChatFormatting.RED), false);

        final int limit = Math.min(homeless.size(), MAX_HOMELESS_LISTED);
        for (int i = 0; i < limit; i++)
        {
            final CitizenPlan cp = homeless.get(i);
            final String displayRole = Messages.roleDisplayLabel(lang, cp.category(), cp.roleLabel());
            final String entry = Messages.homelessEntry(lang, cp.citizen().getName(), displayRole, cp.weight());
            source.sendSuccess(() -> Component.literal(entry).withStyle(ChatFormatting.RED), false);
        }
        if (homeless.size() > limit)
        {
            final int extra = homeless.size() - limit;
            source.sendSuccess(() -> Component.literal(
                Messages.homelessMoreFooter(lang, extra)
            ).withStyle(ChatFormatting.DARK_RED), false);
        }
    }

    private static Component formatMoveHighlight(final CitizenPlan cp, final Language lang)
    {
        final String baseRole = Messages.roleDisplayLabel(lang, cp.category(), cp.roleLabel());
        final String roleInfo = cp.courierUsingWarehouse()
            ? baseRole + "->Warehouse"
            : baseRole;
        final String targetCoords = cp.targetHomePos() != null
            ? formatPos(cp.targetHomePos())
            : Messages.homelessTargetLabel(lang);

        final String distText = Messages.moveDistanceText(
            lang,
            cp.currentHomePos() != null,
            cp.targetHomePos() != null,
            cp.beforeDistance(),
            cp.afterDistance()
        );

        return Component.literal("  • ")
            .withStyle(ChatFormatting.DARK_GRAY)
            .append(Component.literal(cp.citizen().getName()).withStyle(ChatFormatting.WHITE))
            .append(Component.literal(String.format(Locale.ROOT, " [%s, w=%.1f]: ", roleInfo, cp.weight())).withStyle(ChatFormatting.GRAY))
            .append(Component.literal(distText).withStyle(cp.rawDistanceDelta() >= 0.0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW))
            .append(Component.literal(" @ " + targetCoords).withStyle(ChatFormatting.DARK_AQUA));
    }

    private static String formatPos(final BlockPos pos)
    {
        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }

    private static MutableComponent header(final String text)
    {
        return Component.literal(text).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    private static MutableComponent line(final String label, final String value, final ChatFormatting valueColor)
    {
        return Component.literal(label).withStyle(ChatFormatting.GRAY)
            .append(Component.literal(value).withStyle(valueColor));
    }
}
