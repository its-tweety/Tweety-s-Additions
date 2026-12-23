package com.tweetysadditions.feature.movingcompany;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Pure-Java global housing assignment solver that minimizes {@code sum(distance3D * weight)}
 * using {@link HungarianSolver}, with exact descending-weight priority handling when there are
 * more eligible citizens than available bed slots.
 */
public final class WeightedAssignmentSolver
{
    private static final double COST_SCALE = 10_000.0;
    private static final long MAX_SAFE_EDGE_COST = 1_000_000_000_000L;

    public record Candidate(
        int citizenId,
        double weight,
        boolean hasWorkRef,
        int refX,
        int refY,
        int refZ
    )
    {
        public boolean isWeighted()
        {
            return hasWorkRef && weight > 0.0;
        }

        public long weightTierKey()
        {
            return Math.round(weight * COST_SCALE);
        }
    }

    public record BedSlot(int x, int y, int z)
    {
    }

    private WeightedAssignmentSolver()
    {
    }

    public static double euclideanDistance3D(
        final int x1, final int y1, final int z1,
        final int x2, final int y2, final int z2)
    {
        final double dx = (double) x1 - x2;
        final double dy = (double) y1 - y2;
        final double dz = (double) z1 - z2;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static int[] solve(final List<Candidate> candidates, final List<BedSlot> slots)
    {
        final int numCandidates = candidates.size();
        final int numSlots = slots.size();
        final int[] assignment = new int[numCandidates];
        Arrays.fill(assignment, -1);

        if (numCandidates == 0 || numSlots == 0)
        {
            return assignment;
        }

        final List<Integer> weightedIndices = new ArrayList<>();
        final List<Integer> fillerIndices = new ArrayList<>();

        for (int i = 0; i < numCandidates; i++)
        {
            if (candidates.get(i).isWeighted())
            {
                weightedIndices.add(i);
            }
            else
            {
                fillerIndices.add(i);
            }
        }

        final boolean[] slotUsed = new boolean[numSlots];

        if (!weightedIndices.isEmpty())
        {
            if (weightedIndices.size() <= numSlots)
            {
                solveWeightedWithinCapacity(candidates, weightedIndices, slots, assignment, slotUsed);
            }
            else
            {
                solveWeightedOverCapacity(candidates, weightedIndices, slots, assignment, slotUsed);
            }
        }

        fillerIndices.sort(Comparator.comparingInt(idx -> candidates.get(idx).citizenId()));
        int nextFreeSlot = 0;
        for (final int candidateIdx : fillerIndices)
        {
            while (nextFreeSlot < numSlots && slotUsed[nextFreeSlot])
            {
                nextFreeSlot++;
            }
            if (nextFreeSlot >= numSlots)
            {
                break;
            }
            assignment[candidateIdx] = nextFreeSlot;
            slotUsed[nextFreeSlot] = true;
            nextFreeSlot++;
        }

        return assignment;
    }

    private static void solveWeightedWithinCapacity(
        final List<Candidate> candidates,
        final List<Integer> weightedIndices,
        final List<BedSlot> slots,
        final int[] assignment,
        final boolean[] slotUsed)
    {
        final int rows = weightedIndices.size();
        final int cols = slots.size();
        final long[][] costMatrix = new long[rows][cols];

        for (int r = 0; r < rows; r++)
        {
            final Candidate c = candidates.get(weightedIndices.get(r));
            for (int col = 0; col < cols; col++)
            {
                costMatrix[r][col] = scaledWeightedCost(c, slots.get(col));
            }
        }

        final int[] matchedCols = HungarianSolver.solve(costMatrix);
        for (int r = 0; r < rows; r++)
        {
            final int col = matchedCols[r];
            assignment[weightedIndices.get(r)] = col;
            slotUsed[col] = true;
        }
    }

    private static void solveWeightedOverCapacity(
        final List<Candidate> candidates,
        final List<Integer> weightedIndices,
        final List<BedSlot> slots,
        final int[] assignment,
        final boolean[] slotUsed)
    {
        final int numSlots = slots.size();

        final List<Integer> sorted = new ArrayList<>(weightedIndices);
        sorted.sort((a, b) -> {
            final Candidate ca = candidates.get(a);
            final Candidate cb = candidates.get(b);
            final int cmp = Long.compare(cb.weightTierKey(), ca.weightTierKey());
            return cmp != 0 ? cmp : Integer.compare(ca.citizenId(), cb.citizenId());
        });

        final List<Integer> included = new ArrayList<>();
        int guaranteedCount = 0;

        int i = 0;
        while (i < sorted.size() && included.size() < numSlots)
        {
            final long tierKey = candidates.get(sorted.get(i)).weightTierKey();
            int tierEnd = i;
            while (tierEnd < sorted.size() && candidates.get(sorted.get(tierEnd)).weightTierKey() == tierKey)
            {
                tierEnd++;
            }

            final int tierSize = tierEnd - i;
            if (included.size() + tierSize <= numSlots)
            {
                for (int k = i; k < tierEnd; k++)
                {
                    included.add(sorted.get(k));
                }
                guaranteedCount = included.size();
            }
            else
            {
                for (int k = i; k < tierEnd; k++)
                {
                    included.add(sorted.get(k));
                }
                break;
            }
            i = tierEnd;
        }

        final int rows = included.size();
        final int dummyCols = rows - numSlots;

        if (dummyCols <= 0)
        {
            solveWeightedWithinCapacity(candidates, included, slots, assignment, slotUsed);
            return;
        }

        final int totalCols = rows;
        final long[][] costMatrix = new long[rows][totalCols];
        long maxRealCost = 0L;

        for (int r = 0; r < rows; r++)
        {
            final Candidate c = candidates.get(included.get(r));
            for (int col = 0; col < numSlots; col++)
            {
                final long edgeCost = scaledWeightedCost(c, slots.get(col));
                costMatrix[r][col] = edgeCost;
                if (edgeCost > maxRealCost)
                {
                    maxRealCost = edgeCost;
                }
            }
        }

        final long guaranteedPenalty = safeGuaranteedPenalty(maxRealCost, numSlots);

        for (int r = 0; r < rows; r++)
        {
            final long dummyCost = (r < guaranteedCount) ? guaranteedPenalty : 0L;
            for (int col = numSlots; col < totalCols; col++)
            {
                costMatrix[r][col] = dummyCost;
            }
        }

        final int[] matchedCols = HungarianSolver.solve(costMatrix);
        for (int r = 0; r < rows; r++)
        {
            final int col = matchedCols[r];
            if (col < numSlots)
            {
                assignment[included.get(r)] = col;
                slotUsed[col] = true;
            }
        }
    }

    private static long scaledWeightedCost(final Candidate candidate, final BedSlot slot)
    {
        final double dist = euclideanDistance3D(
            candidate.refX(), candidate.refY(), candidate.refZ(),
            slot.x(), slot.y(), slot.z()
        );
        final double scaled = dist * candidate.weight() * COST_SCALE;
        if (!Double.isFinite(scaled) || scaled <= 0.0)
        {
            return 0L;
        }
        return Math.min(MAX_SAFE_EDGE_COST, Math.round(scaled));
    }

    private static long safeGuaranteedPenalty(final long maxRealCost, final int numSlots)
    {
        final long base = Math.max(1L, maxRealCost) + 1L;
        final long multiplier = (long) numSlots + 2L;
        final long maxAllowed = Long.MAX_VALUE / 8L;
        if (base > maxAllowed / multiplier)
        {
            return maxAllowed;
        }
        return base * multiplier;
    }
}
