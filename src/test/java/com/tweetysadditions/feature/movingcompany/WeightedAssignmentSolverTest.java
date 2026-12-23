package com.tweetysadditions.feature.movingcompany;

import com.tweetysadditions.feature.movingcompany.WeightedAssignmentSolver.BedSlot;
import com.tweetysadditions.feature.movingcompany.WeightedAssignmentSolver.Candidate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeightedAssignmentSolverTest
{
    @Test
    void hungarianMatchesBruteForceOnSmallMatrices()
    {
        final Random rng = new Random(42L);
        for (int trial = 0; trial < 25; trial++)
        {
            final int n = 5;
            final int m = 7;
            final long[][] cost = new long[n][m];
            for (int i = 0; i < n; i++)
            {
                for (int j = 0; j < m; j++)
                {
                    cost[i][j] = rng.nextInt(1000);
                }
            }

            final int[] result = HungarianSolver.solve(cost);
            assertEquals(n, result.length);

            final Set<Integer> usedCols = new HashSet<>();
            long solverTotal = 0;
            for (int i = 0; i < n; i++)
            {
                assertTrue(result[i] >= 0 && result[i] < m);
                assertTrue(usedCols.add(result[i]), "Duplicate column assigned");
                solverTotal += cost[i][result[i]];
            }

            final long bruteForceBest = bruteForceMin(cost, 0, new boolean[m], 0L);
            assertEquals(bruteForceBest, solverTotal, "Hungarian result must equal global optimum");
        }
    }

    @Test
    void hungarianRejectsMoreRowsThanCols()
    {
        assertThrows(IllegalArgumentException.class, () -> HungarianSolver.solve(new long[3][2]));
    }

    @Test
    void higherWeightWorkerWinsCloserHouseWhenCompeting()
    {
        final List<Candidate> candidates = List.of(
            new Candidate(1, 1.0, true, 0, 64, 0),
            new Candidate(2, 3.0, true, 0, 64, 0)
        );
        final List<BedSlot> slots = List.of(
            new BedSlot(100, 64, 0),
            new BedSlot(10, 64, 0)
        );

        final int[] assigned = WeightedAssignmentSolver.solve(candidates, slots);
        assertEquals(0, assigned[0]);
        assertEquals(1, assigned[1]);
    }

    @Test
    void uses3DEuclideanDistanceIncludingElevation()
    {
        final List<Candidate> candidates = List.of(
            new Candidate(1, 2.0, true, 0, 64, 0)
        );
        final List<BedSlot> slots = List.of(
            new BedSlot(5, 104, 0),
            new BedSlot(20, 64, 0)
        );

        final int[] assigned = WeightedAssignmentSolver.solve(candidates, slots);
        assertEquals(1, assigned[0]);
    }

    @Test
    void optionCPupilOptimizedTowardSchoolWhileNonSchoolChildIsFiller()
    {
        final List<Candidate> candidates = List.of(
            new Candidate(1, 0.0, false, 0, 0, 0),
            new Candidate(2, 0.5, true, 0, 64, 0),
            new Candidate(3, 3.0, true, 100, 64, 0)
        );
        final List<BedSlot> slots = List.of(
            new BedSlot(5, 64, 0),
            new BedSlot(105, 64, 0),
            new BedSlot(500, 64, 0)
        );

        final int[] assigned = WeightedAssignmentSolver.solve(candidates, slots);
        assertEquals(2, assigned[0]);
        assertEquals(0, assigned[1]);
        assertEquals(1, assigned[2]);
    }

    @Test
    void overcapacityGuaranteesHigherWeightTiersFirst()
    {
        final List<Candidate> candidates = List.of(
            new Candidate(1, 3.0, true, 500, 64, 0),
            new Candidate(2, 2.0, true, 200, 64, 0),
            new Candidate(3, 2.0, true, 10, 64, 0),
            new Candidate(4, 1.0, true, 1, 64, 0),
            new Candidate(5, 0.0, false, 0, 0, 0)
        );
        final List<BedSlot> slots = List.of(
            new BedSlot(0, 64, 0),
            new BedSlot(0, 64, 0)
        );

        final int[] assigned = WeightedAssignmentSolver.solve(candidates, slots);
        assertTrue(assigned[0] >= 0);
        assertEquals(-1, assigned[1]);
        assertTrue(assigned[2] >= 0);
        assertEquals(-1, assigned[3]);
        assertEquals(-1, assigned[4]);
    }

    @Test
    void handlesZeroBedsAndZeroCandidatesWithoutError()
    {
        final int[] noBeds = WeightedAssignmentSolver.solve(
            List.of(new Candidate(1, 3.0, true, 0, 64, 0)),
            List.of()
        );
        assertEquals(1, noBeds.length);
        assertEquals(-1, noBeds[0]);

        final int[] noCitizens = WeightedAssignmentSolver.solve(
            List.of(),
            List.of(new BedSlot(0, 64, 0))
        );
        assertEquals(0, noCitizens.length);
    }

    @Test
    void largeColonyProducesValidUniqueAssignmentsQuickly()
    {
        final Random rng = new Random(12345L);
        final List<Candidate> candidates = new ArrayList<>();
        final double[] weights = {3.0, 2.0, 1.0, 0.5, 0.0};
        for (int i = 0; i < 150; i++)
        {
            final double w = weights[i % weights.length];
            candidates.add(new Candidate(
                i + 1,
                w,
                w > 0.0,
                rng.nextInt(400) - 200,
                60 + rng.nextInt(30),
                rng.nextInt(400) - 200
            ));
        }

        final List<BedSlot> slots = new ArrayList<>();
        for (int j = 0; j < 180; j++)
        {
            slots.add(new BedSlot(rng.nextInt(400) - 200, 60 + rng.nextInt(30), rng.nextInt(400) - 200));
        }

        final int[] assigned = WeightedAssignmentSolver.solve(candidates, slots);
        final Set<Integer> uniqueBeds = new HashSet<>();
        for (final int bed : assigned)
        {
            assertTrue(bed >= 0 && bed < slots.size());
            assertTrue(uniqueBeds.add(bed));
        }
    }

    private static long bruteForceMin(final long[][] cost, final int row, final boolean[] used, final long acc)
    {
        if (row == cost.length)
        {
            return acc;
        }
        long best = Long.MAX_VALUE;
        for (int col = 0; col < cost[0].length; col++)
        {
            if (!used[col])
            {
                used[col] = true;
                best = Math.min(best, bruteForceMin(cost, row + 1, used, acc + cost[row][col]));
                used[col] = false;
            }
        }
        return best;
    }
}
