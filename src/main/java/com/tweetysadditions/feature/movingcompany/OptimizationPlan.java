package com.tweetysadditions.feature.movingcompany;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.core.colony.buildings.modules.LivingBuildingModule;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Immutable data structures describing a computed housing optimization plan and its execution outcome.
 */
public record OptimizationPlan(
    int colonyId,
    String colonyName,
    boolean colonyAutoHousingMode,
    int totalHousingBuildings,
    int totalAvailableBeds,
    int lockedHousingModules,
    int lockedBedsSkipped,
    int autoOverrideHousingModules,
    int excludedGuardsAndWorkAtHome,
    int excludedLockedResidents,
    int eligibleWorkers,
    int eligiblePupils,
    int eligibleUnemployedAdults,
    int eligibleNonPupilChildren,
    List<LivingBuildingModule> unlockedModules,
    List<CitizenPlan> assignments,
    List<CitizenPlan> moves,
    List<CitizenPlan> homelessAfter,
    int weightedHousedBefore,
    int weightedHousedAfter,
    int weightedHomelessBefore,
    double beforeWeightedAvgDistance,
    double afterWeightedAvgDistance,
    double improvementPercent
)
{
    public enum CitizenCategory
    {
        WORKER,
        PUPIL,
        UNEMPLOYED_ADULT,
        CHILD_NO_SCHOOL
    }

    public record HousingSlotTarget(
        IBuilding building,
        LivingBuildingModule module,
        BlockPos hutPos
    )
    {
    }

    public record CitizenPlan(
        ICitizenData citizen,
        CitizenCategory category,
        String roleLabel,
        double weight,
        @Nullable BlockPos workRefPos,
        boolean courierUsingWarehouse,
        @Nullable IBuilding currentHomeBuilding,
        @Nullable LivingBuildingModule currentHomeModule,
        @Nullable BlockPos currentHomePos,
        @Nullable IBuilding targetHomeBuilding,
        @Nullable LivingBuildingModule targetHomeModule,
        @Nullable BlockPos targetHomePos,
        double beforeDistance,
        double afterDistance
    )
    {
        public boolean isWeighted()
        {
            return workRefPos != null && weight > 0.0;
        }

        public boolean isMoved()
        {
            return currentHomeModule != targetHomeModule;
        }

        public double weightedDistanceDelta()
        {
            if (!isWeighted() || currentHomePos == null || targetHomePos == null)
            {
                return 0.0;
            }
            return (beforeDistance - afterDistance) * weight;
        }

        public double rawDistanceDelta()
        {
            if (!isWeighted() || currentHomePos == null || targetHomePos == null)
            {
                return 0.0;
            }
            return beforeDistance - afterDistance;
        }
    }

    public record ApplyResult(
        OptimizationPlan plan,
        boolean switchedToManual,
        int housesSwitchedToManual,
        int movedCount,
        int failedAssignments
    )
    {
    }

    public int totalEligibleCitizens()
    {
        return assignments.size();
    }
}
