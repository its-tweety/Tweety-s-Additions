package com.tweetysadditions.feature.movingcompany;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.HiringMode;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.workerbuildings.IWareHouse;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.buildings.modules.LivingBuildingModule;
import com.minecolonies.core.colony.buildings.modules.WorkAtHomeBuildingModule;
import com.minecolonies.core.colony.buildings.modules.settings.BoolSetting;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingTownHall;
import com.minecolonies.core.colony.jobs.AbstractJobGuard;
import com.minecolonies.core.colony.jobs.JobDeliveryman;
import com.minecolonies.core.colony.jobs.JobPupil;
import com.tweetysadditions.TweetysAdditionsMod;
import com.tweetysadditions.config.TweetysConfig;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.ApplyResult;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.CitizenCategory;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.CitizenPlan;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.HousingSlotTarget;
import com.tweetysadditions.feature.movingcompany.WeightedAssignmentSolver.BedSlot;
import com.tweetysadditions.feature.movingcompany.WeightedAssignmentSolver.Candidate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Integrates MineColonies server-side colony/citizen/housing APIs with {@link WeightedAssignmentSolver}.
 */
public final class HousingOptimizer
{
    private HousingOptimizer()
    {
    }

    public static boolean isAutoHousingMode(final IColony colony)
    {
        final BoolSetting setting = colony.getSettings().getSetting(BuildingTownHall.AUTO_HOUSING_MODE);
        return setting != null && Boolean.TRUE.equals(setting.getValue());
    }

    public static void setManualHousingMode(final IColony colony, @Nullable final ServerPlayer actor)
    {
        colony.getSettings().updateSetting(BuildingTownHall.AUTO_HOUSING_MODE, new BoolSetting(false), actor);
        colony.markDirty();
    }

    public static OptimizationPlan computePlan(final IColony colony)
    {
        final boolean autoHousing = isAutoHousingMode(colony);

        final List<IBuilding> allBuildings = new ArrayList<>(colony.getServerBuildingManager().getBuildings().values());
        allBuildings.sort(Comparator
            .comparingInt((IBuilding b) -> b.getPosition().getX())
            .thenComparingInt(b -> b.getPosition().getY())
            .thenComparingInt(b -> b.getPosition().getZ()));

        final List<HousingSlotTarget> slotTargets = new ArrayList<>();
        final List<BedSlot> solverSlots = new ArrayList<>();
        final List<LivingBuildingModule> unlockedModules = new ArrayList<>();
        final Set<Integer> lockedCitizenIds = new HashSet<>();

        int totalHousingBuildings = 0;
        int lockedHousingModules = 0;
        int lockedBedsSkipped = 0;
        int autoOverrideHousingModules = 0;

        for (final IBuilding building : allBuildings)
        {
            if (building == null || building.getBuildingLevel() < 1)
            {
                continue;
            }
            if (!building.hasModule(LivingBuildingModule.class) || building.hasModule(WorkAtHomeBuildingModule.class))
            {
                continue;
            }

            final List<LivingBuildingModule> livingModules = building.getModules(LivingBuildingModule.class);
            if (livingModules.isEmpty())
            {
                continue;
            }

            boolean countedBuilding = false;
            for (final LivingBuildingModule module : livingModules)
            {
                if (module.getHiringMode() == HiringMode.LOCKED)
                {
                    lockedHousingModules++;
                    lockedBedsSkipped += Math.max(0, module.getModuleMax());
                    for (final ICitizenData resident : module.getAssignedCitizen())
                    {
                        if (resident != null)
                        {
                            lockedCitizenIds.add(resident.getId());
                        }
                    }
                    continue;
                }

                if (module.getHiringMode() == HiringMode.AUTO)
                {
                    autoOverrideHousingModules++;
                }

                final int capacity = Math.max(0, module.getModuleMax());
                if (capacity <= 0)
                {
                    continue;
                }

                unlockedModules.add(module);
                if (!countedBuilding)
                {
                    totalHousingBuildings++;
                    countedBuilding = true;
                }

                final BlockPos hutPos = building.getPosition();
                final HousingSlotTarget target = new HousingSlotTarget(building, module, hutPos);
                for (int bed = 0; bed < capacity; bed++)
                {
                    slotTargets.add(target);
                    solverSlots.add(new BedSlot(hutPos.getX(), hutPos.getY(), hutPos.getZ()));
                }
            }
        }

        final List<ICitizenData> citizens = new ArrayList<>(colony.getCitizenManager().getCitizens());
        citizens.sort(Comparator.comparingInt(ICitizenData::getId));

        final List<EligibleCitizen> eligibleCitizens = new ArrayList<>();
        final List<Candidate> solverCandidates = new ArrayList<>();

        int excludedGuardsAndWorkAtHome = 0;
        int excludedLockedResidents = 0;
        int eligibleWorkers = 0;
        int eligiblePupils = 0;
        int eligibleUnemployedAdults = 0;
        int eligibleNonPupilChildren = 0;

        for (final ICitizenData citizen : citizens)
        {
            if (citizen == null)
            {
                continue;
            }

            if (lockedCitizenIds.contains(citizen.getId()) || isInLockedHouse(citizen))
            {
                excludedLockedResidents++;
                continue;
            }

            if (isGuardOrWorkAtHome(citizen))
            {
                excludedGuardsAndWorkAtHome++;
                continue;
            }

            final IBuilding currentHome = citizen.getHomeBuilding();
            final LivingBuildingModule currentModule = findAssignedLivingModule(currentHome, citizen);
            final BlockPos currentHomePos = currentHome != null ? currentHome.getPosition() : null;

            final IJob<?> job = citizen.getJob();
            final IBuilding workBuilding = citizen.getWorkBuilding();

            final CitizenCategory category;
            final String roleLabel;
            final double weight;
            final BlockPos workRefPos;
            boolean courierUsingWarehouse = false;

            if (citizen.isChild())
            {
                if (job instanceof JobPupil && workBuilding != null)
                {
                    category = CitizenCategory.PUPIL;
                    roleLabel = "pupil";
                    weight = TweetysConfig.getPupilWeight();
                    workRefPos = weight > 0.0 ? workBuilding.getPosition() : null;
                    eligiblePupils++;
                }
                else
                {
                    category = CitizenCategory.CHILD_NO_SCHOOL;
                    roleLabel = "child";
                    weight = 0.0;
                    workRefPos = null;
                    eligibleNonPupilChildren++;
                }
            }
            else if (job != null && workBuilding != null)
            {
                category = CitizenCategory.WORKER;
                final ResourceLocation jobKey = job.getJobRegistryEntry() != null ? job.getJobRegistryEntry().getKey() : null;
                roleLabel = jobKey != null ? jobKey.getPath() : "worker";
                weight = TweetysConfig.getWorkerWeight(jobKey);

                if (job instanceof final JobDeliveryman deliveryJob)
                {
                    final IWareHouse warehouse = deliveryJob.findWareHouse();
                    if (warehouse != null)
                    {
                        workRefPos = warehouse.getPosition();
                        courierUsingWarehouse = true;
                    }
                    else
                    {
                        workRefPos = workBuilding.getPosition();
                    }
                }
                else
                {
                    workRefPos = workBuilding.getPosition();
                }
                eligibleWorkers++;
            }
            else
            {
                category = CitizenCategory.UNEMPLOYED_ADULT;
                roleLabel = "unemployed";
                weight = 0.0;
                workRefPos = null;
                eligibleUnemployedAdults++;
            }

            eligibleCitizens.add(new EligibleCitizen(
                citizen,
                category,
                roleLabel,
                weight,
                workRefPos,
                courierUsingWarehouse,
                currentHome,
                currentModule,
                currentHomePos
            ));

            final boolean hasRef = workRefPos != null && weight > 0.0;
            solverCandidates.add(new Candidate(
                citizen.getId(),
                hasRef ? weight : 0.0,
                hasRef,
                hasRef ? workRefPos.getX() : 0,
                hasRef ? workRefPos.getY() : 0,
                hasRef ? workRefPos.getZ() : 0
            ));
        }

        final int[] matchedSlots = WeightedAssignmentSolver.solve(solverCandidates, solverSlots);

        final List<CitizenPlan> assignments = new ArrayList<>(eligibleCitizens.size());
        final List<CitizenPlan> moves = new ArrayList<>();
        final List<CitizenPlan> homelessAfter = new ArrayList<>();

        double beforeWeightedSum = 0.0;
        double beforeWeightTotal = 0.0;
        double afterWeightedSum = 0.0;
        double afterWeightTotal = 0.0;
        int weightedHousedBefore = 0;
        int weightedHousedAfter = 0;
        int weightedHomelessBefore = 0;

        for (int i = 0; i < eligibleCitizens.size(); i++)
        {
            final EligibleCitizen ec = eligibleCitizens.get(i);
            final int slotIdx = matchedSlots[i];
            final HousingSlotTarget target = slotIdx >= 0 ? slotTargets.get(slotIdx) : null;

            final IBuilding targetHome = target != null ? target.building() : null;
            final LivingBuildingModule targetModule = target != null ? target.module() : null;
            final BlockPos targetHomePos = target != null ? target.hutPos() : null;

            final boolean weighted = ec.workRefPos != null && ec.weight > 0.0;
            final double beforeDist = (weighted && ec.currentHomePos != null)
                ? distance3D(ec.currentHomePos, ec.workRefPos)
                : Double.NaN;
            final double afterDist = (weighted && targetHomePos != null)
                ? distance3D(targetHomePos, ec.workRefPos)
                : Double.NaN;

            if (weighted)
            {
                if (ec.currentHomePos != null)
                {
                    beforeWeightedSum += beforeDist * ec.weight;
                    beforeWeightTotal += ec.weight;
                    weightedHousedBefore++;
                }
                else
                {
                    weightedHomelessBefore++;
                }

                if (targetHomePos != null)
                {
                    afterWeightedSum += afterDist * ec.weight;
                    afterWeightTotal += ec.weight;
                    weightedHousedAfter++;
                }
            }

            final CitizenPlan plan = new CitizenPlan(
                ec.citizen,
                ec.category,
                ec.roleLabel,
                ec.weight,
                ec.workRefPos,
                ec.courierUsingWarehouse,
                ec.currentHomeBuilding,
                ec.currentHomeModule,
                ec.currentHomePos,
                targetHome,
                targetModule,
                targetHomePos,
                beforeDist,
                afterDist
            );

            assignments.add(plan);
            if (plan.isMoved())
            {
                moves.add(plan);
            }
            if (targetModule == null)
            {
                homelessAfter.add(plan);
            }
        }

        final double beforeAvg = beforeWeightTotal > 0.0 ? beforeWeightedSum / beforeWeightTotal : 0.0;
        final double afterAvg = afterWeightTotal > 0.0 ? afterWeightedSum / afterWeightTotal : 0.0;
        final double improvementPct = beforeAvg > 0.0 ? ((beforeAvg - afterAvg) / beforeAvg) * 100.0 : 0.0;

        return new OptimizationPlan(
            colony.getID(),
            colony.getName(),
            autoHousing,
            totalHousingBuildings,
            slotTargets.size(),
            lockedHousingModules,
            lockedBedsSkipped,
            autoOverrideHousingModules,
            excludedGuardsAndWorkAtHome,
            excludedLockedResidents,
            eligibleWorkers,
            eligiblePupils,
            eligibleUnemployedAdults,
            eligibleNonPupilChildren,
            unlockedModules,
            assignments,
            moves,
            homelessAfter,
            weightedHousedBefore,
            weightedHousedAfter,
            weightedHomelessBefore,
            beforeAvg,
            afterAvg,
            improvementPct
        );
    }

    public static int setAllUnlockedHousesToManual(final IColony colony)
    {
        int switched = 0;
        for (final IBuilding building : colony.getServerBuildingManager().getBuildings().values())
        {
            if (building == null || !building.hasModule(LivingBuildingModule.class) || building.hasModule(WorkAtHomeBuildingModule.class))
            {
                continue;
            }
            for (final LivingBuildingModule module : building.getModules(LivingBuildingModule.class))
            {
                final HiringMode mode = module.getHiringMode();
                if (mode != HiringMode.LOCKED && mode != HiringMode.MANUAL)
                {
                    module.setHiringMode(HiringMode.MANUAL);
                    switched++;
                }
            }
        }
        return switched;
    }

    public static ApplyResult applyPlan(
        final IColony colony,
        final OptimizationPlan plan,
        final boolean forceManual,
        @Nullable final ServerPlayer actor)
    {
        boolean switchedToManual = false;
        if (isAutoHousingMode(colony))
        {
            if (!forceManual)
            {
                throw new IllegalStateException("Colony is in Automatic Housing Mode and forceManual is false.");
            }
            setManualHousingMode(colony, actor);
            switchedToManual = true;
        }

        int housesSwitchedToManual = 0;
        if (forceManual)
        {
            housesSwitchedToManual = setAllUnlockedHousesToManual(colony);
        }

        final List<CitizenPlan> moves = plan.moves();
        if (moves.isEmpty())
        {
            if (switchedToManual || housesSwitchedToManual > 0)
            {
                colony.markDirty();
            }
            return new ApplyResult(plan, switchedToManual, housesSwitchedToManual, 0, 0);
        }

        for (final CitizenPlan move : moves)
        {
            final ICitizenData citizen = move.citizen();
            wakeUpIfSleeping(citizen);

            final LivingBuildingModule currentModule = move.currentHomeModule();
            if (currentModule != null && currentModule.getHiringMode() != HiringMode.LOCKED)
            {
                currentModule.removeCitizen(citizen);
            }
            else if (move.currentHomeBuilding() != null && move.currentHomeBuilding().hasModule(LivingBuildingModule.class))
            {
                for (final LivingBuildingModule mod : move.currentHomeBuilding().getModules(LivingBuildingModule.class))
                {
                    if (mod.getHiringMode() != HiringMode.LOCKED && mod.hasAssignedCitizen(citizen))
                    {
                        mod.removeCitizen(citizen);
                    }
                }
            }

            for (final LivingBuildingModule unlocked : plan.unlockedModules())
            {
                if (unlocked.hasAssignedCitizen(citizen))
                {
                    unlocked.removeCitizen(citizen);
                }
            }
        }

        int movedCount = 0;
        int failedAssignments = 0;
        for (final CitizenPlan move : moves)
        {
            final LivingBuildingModule targetModule = move.targetHomeModule();
            if (targetModule == null)
            {
                movedCount++;
                continue;
            }

            final boolean assigned = targetModule.assignCitizen(move.citizen());
            if (assigned)
            {
                movedCount++;
            }
            else
            {
                failedAssignments++;
                TweetysAdditionsMod.LOGGER.warn(
                    "Failed to assign citizen '{}' (id={}) to housing at {} in colony #{} (assigned={}/{})",
                    move.citizen().getName(),
                    move.citizen().getId(),
                    move.targetHomePos(),
                    colony.getID(),
                    targetModule.getAssignedCitizen().size(),
                    targetModule.getModuleMax()
                );
            }
        }

        colony.getCitizenManager().calculateMaxCitizens();
        colony.getCitizenManager().markDirty();
        colony.markDirty();

        return new ApplyResult(plan, switchedToManual, housesSwitchedToManual, movedCount, failedAssignments);
    }

    private static boolean isInLockedHouse(final ICitizenData citizen)
    {
        final IBuilding home = citizen.getHomeBuilding();
        if (home == null || !home.hasModule(LivingBuildingModule.class))
        {
            return false;
        }
        final LivingBuildingModule module = findAssignedLivingModule(home, citizen);
        return module != null && module.getHiringMode() == HiringMode.LOCKED;
    }

    private static boolean isGuardOrWorkAtHome(final ICitizenData citizen)
    {
        final IJob<?> job = citizen.getJob();
        if (job instanceof AbstractJobGuard)
        {
            return true;
        }

        final IBuilding work = citizen.getWorkBuilding();
        final IBuilding home = citizen.getHomeBuilding();

        if (work != null && work.hasModule(WorkAtHomeBuildingModule.class))
        {
            for (final WorkAtHomeBuildingModule workAtHome : work.getModules(WorkAtHomeBuildingModule.class))
            {
                if (workAtHome.hasAssignedCitizen(citizen))
                {
                    return true;
                }
            }
        }

        if (home != null && work != null && home.equals(work))
        {
            return true;
        }

        return home != null && !home.hasModule(LivingBuildingModule.class);
    }

    @Nullable
    private static LivingBuildingModule findAssignedLivingModule(@Nullable final IBuilding home, final ICitizenData citizen)
    {
        if (home == null || !home.hasModule(LivingBuildingModule.class))
        {
            return null;
        }
        final List<LivingBuildingModule> modules = home.getModules(LivingBuildingModule.class);
        for (final LivingBuildingModule module : modules)
        {
            if (module.hasAssignedCitizen(citizen))
            {
                return module;
            }
        }
        return modules.isEmpty() ? null : modules.getFirst();
    }

    private static void wakeUpIfSleeping(final ICitizenData citizen)
    {
        final Optional<AbstractEntityCitizen> optEntity = citizen.getEntity();
        if (optEntity.isPresent())
        {
            final AbstractEntityCitizen entity = optEntity.get();
            if (entity.getCitizenSleepHandler().isAsleep())
            {
                entity.getCitizenSleepHandler().onWakeUp();
            }
        }
    }

    private static double distance3D(final BlockPos a, final BlockPos b)
    {
        return WeightedAssignmentSolver.euclideanDistance3D(
            a.getX(), a.getY(), a.getZ(),
            b.getX(), b.getY(), b.getZ()
        );
    }

    private record EligibleCitizen(
        ICitizenData citizen,
        CitizenCategory category,
        String roleLabel,
        double weight,
        @Nullable BlockPos workRefPos,
        boolean courierUsingWarehouse,
        @Nullable IBuilding currentHomeBuilding,
        @Nullable LivingBuildingModule currentHomeModule,
        @Nullable BlockPos currentHomePos
    )
    {
    }
}
