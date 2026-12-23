package com.tweetysadditions.feature.movingcompany;

import java.util.Arrays;

/**
 * Exact Minimum Cost Bipartite Matching solver (Kuhn-Munkres / Hungarian algorithm)
 * supporting rectangular cost matrices ({@code rows <= cols}) in {@code O(rows^2 * cols)} time.
 *
 * <p>Uses exact {@code long} integer arithmetic to avoid floating-point dual-potential drift.</p>
 */
public final class HungarianSolver
{
    private HungarianSolver()
    {
    }

    /**
     * Solves the rectangular minimum-cost assignment problem.
     *
     * @param costMatrix matrix of dimensions {@code rows x cols} where {@code rows <= cols}.
     *                   Every entry must be non-negative and small enough to prevent {@code long} overflow.
     * @return array of length {@code rows} where {@code result[i]} is the assigned column index {@code [0, cols)}.
     */
    public static int[] solve(final long[][] costMatrix)
    {
        final int n = costMatrix.length;
        if (n == 0)
        {
            return new int[0];
        }
        final int m = costMatrix[0].length;
        if (n > m)
        {
            throw new IllegalArgumentException(
                "HungarianSolver requires rows <= cols, got " + n + " rows and " + m + " cols"
            );
        }

        final long[] u = new long[n + 1];
        final long[] v = new long[m + 1];
        final int[] p = new int[m + 1];
        final int[] way = new int[m + 1];

        for (int i = 1; i <= n; i++)
        {
            p[0] = i;
            int j0 = 0;
            final long[] minv = new long[m + 1];
            Arrays.fill(minv, Long.MAX_VALUE);
            final boolean[] used = new boolean[m + 1];

            do
            {
                used[j0] = true;
                final int i0 = p[j0];
                long delta = Long.MAX_VALUE;
                int j1 = 0;

                for (int j = 1; j <= m; j++)
                {
                    if (!used[j])
                    {
                        final long cur = costMatrix[i0 - 1][j - 1] - u[i0] - v[j];
                        if (cur < minv[j])
                        {
                            minv[j] = cur;
                            way[j] = j0;
                        }
                        if (minv[j] < delta)
                        {
                            delta = minv[j];
                            j1 = j;
                        }
                    }
                }

                for (int j = 0; j <= m; j++)
                {
                    if (used[j])
                    {
                        u[p[j]] += delta;
                        v[j] -= delta;
                    }
                    else
                    {
                        minv[j] -= delta;
                    }
                }

                j0 = j1;
            }
            while (p[j0] != 0);

            do
            {
                final int j1 = way[j0];
                p[j0] = p[j1];
                j0 = j1;
            }
            while (j0 != 0);
        }

        final int[] assignment = new int[n];
        Arrays.fill(assignment, -1);
        for (int j = 1; j <= m; j++)
        {
            if (p[j] != 0)
            {
                assignment[p[j] - 1] = j - 1;
            }
        }
        return assignment;
    }
}
