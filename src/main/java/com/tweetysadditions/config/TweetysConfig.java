package com.tweetysadditions.config;

import com.tweetysadditions.TweetysAdditionsMod;
import com.tweetysadditions.i18n.Language;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Unified server-side TOML configuration for Tweety's Additions.
 * Stored per-world in {@code serverconfig/tweetys_additions-server.toml} and synced to clients on join.
 */
public final class TweetysConfig
{
    public static final Language DEFAULT_LANGUAGE = Language.EN;
    public static final double DEFAULT_LASER_MAX_RANGE = 128.0;
    public static final double DEFAULT_WORKER_WEIGHT_VALUE = 1.0;
    public static final double DEFAULT_PUPIL_WEIGHT_VALUE = 0.5;
    public static final String PUPIL_JOB_ID = "minecolonies:pupil";

    public static final List<String> DEFAULT_JOB_WEIGHT_ENTRIES = List.of(
        // Priority 3.0 — High-travel gatherers & couriers
        "minecolonies:deliveryman=3.0",
        "minecolonies:miner=3.0",
        "minecolonies:quarrier=3.0",
        "minecolonies:lumberjack=3.0",
        // Priority 2.0 — Medium-travel field & service workers
        "minecolonies:builder=2.0",
        "minecolonies:farmer=2.0",
        "minecolonies:fisherman=2.0",
        "minecolonies:cook=2.0",
        // Priority 1.0 — Indoor / crafter / research workers (also the default fallback)
        "minecolonies:researcher=1.0",
        "minecolonies:chef=1.0",
        "minecolonies:baker=1.0",
        "minecolonies:sawmill=1.0",
        "minecolonies:stonemason=1.0",
        "minecolonies:blacksmith=1.0",
        "minecolonies:smelter=1.0",
        "minecolonies:stonesmeltery=1.0"
    );

    private static volatile Language cachedLanguage = DEFAULT_LANGUAGE;
    private static volatile double cachedLaserMaxRange = DEFAULT_LASER_MAX_RANGE;
    private static volatile double cachedDefaultWorkerWeight = DEFAULT_WORKER_WEIGHT_VALUE;
    private static volatile double cachedPupilWeight = DEFAULT_PUPIL_WEIGHT_VALUE;
    private static volatile Map<String, Double> cachedJobWeights = parseJobWeights(DEFAULT_JOB_WEIGHT_ENTRIES);

    private static final class SpecHolder
    {
        private static final ModConfigSpec SPEC;
        private static final ModConfigSpec.EnumValue<Language> LANGUAGE;
        private static final ModConfigSpec.DoubleValue LASER_MAX_RANGE;
        private static final ModConfigSpec.DoubleValue DEFAULT_WORKER_WEIGHT;
        private static final ModConfigSpec.DoubleValue PUPIL_WEIGHT;
        private static final ModConfigSpec.ConfigValue<List<? extends String>> JOB_WEIGHTS;

        static
        {
            final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

            builder.comment(
                "Tweety's Additions — General Settings"
            ).push("general");

            LANGUAGE = builder
                .comment(
                    "Language for server chat messages (e.g. Moving Company commands).",
                    "EN = English (default), IT = Italian."
                )
                .defineEnum("language", DEFAULT_LANGUAGE);

            builder.pop();

            builder.comment(
                "Tweety's Additions — Laser Pointer Settings"
            ).push("laser_pointer");

            LASER_MAX_RANGE = builder
                .comment(
                    "Maximum range (in blocks) of the Laser Pointer beam."
                )
                .defineInRange("maxRange", DEFAULT_LASER_MAX_RANGE, 16.0, 256.0);

            builder.pop();

            builder.comment(
                "Tweety's Additions — MineColonies Moving Company Weights",
                "Controls the role weights used to minimize sum(distance_3D * weight) when running /movingcompany.",
                "Higher weights prioritize closer housing AND guarantee beds first when citizens outnumber available beds."
            ).push("moving_company");

            DEFAULT_WORKER_WEIGHT = builder
                .comment(
                    "Fallback weight for any employed civilian worker whose job ID is not explicitly listed in jobWeights",
                    "(including unlisted MineColonies jobs and jobs added by third-party addons)."
                )
                .defineInRange("defaultWorkerWeight", DEFAULT_WORKER_WEIGHT_VALUE, 0.0, 1000.0);

            PUPIL_WEIGHT = builder
                .comment(
                    "Weight for children enrolled in a School (minecolonies:pupil), optimized toward their BuildingSchool.",
                    "Set to 0.0 to treat school pupils as pure filler (same as non-school children and unemployed adults).",
                    "Children not enrolled in a School always have weight 0.0."
                )
                .defineInRange("pupilWeight", DEFAULT_PUPIL_WEIGHT_VALUE, 0.0, 1000.0);

            JOB_WEIGHTS = builder
                .comment(
                    "Per-job weight overrides in 'job_id=weight' format.",
                    "You may specify a full ResourceLocation ('minecolonies:deliveryman=3.0', 'othermod:custom_job=2.5')",
                    "or omit the namespace to default to 'minecolonies:' ('deliveryman=3.0').",
                    "Note: in MineColonies, 'minecolonies:cook' is the Restaurant/Dining Hall Waiter and 'minecolonies:chef' is the Kitchen Chef."
                )
                .defineListAllowEmpty(
                    "jobWeights",
                    () -> DEFAULT_JOB_WEIGHT_ENTRIES,
                    () -> "minecolonies:deliveryman=3.0",
                    TweetysConfig::isValidWeightEntry
                );

            builder.pop();
            SPEC = builder.build();
        }
    }

    private TweetysConfig()
    {
    }

    public static ModConfigSpec getSpec()
    {
        return SpecHolder.SPEC;
    }

    public static void onConfigLoad(final ModConfigEvent.Loading event)
    {
        if (event.getConfig().getSpec() == SpecHolder.SPEC)
        {
            bake();
        }
    }

    public static void onConfigReload(final ModConfigEvent.Reloading event)
    {
        if (event.getConfig().getSpec() == SpecHolder.SPEC)
        {
            bake();
        }
    }

    public static void bake()
    {
        cachedLanguage = SpecHolder.LANGUAGE.get();
        cachedLaserMaxRange = sanitizeRange(SpecHolder.LASER_MAX_RANGE.get());
        cachedDefaultWorkerWeight = sanitizeWeight(SpecHolder.DEFAULT_WORKER_WEIGHT.get());
        cachedPupilWeight = sanitizeWeight(SpecHolder.PUPIL_WEIGHT.get());
        cachedJobWeights = parseJobWeights(SpecHolder.JOB_WEIGHTS.get(), TweetysAdditionsMod.LOGGER::warn);
    }

    public static Language getLanguage()
    {
        return cachedLanguage;
    }

    public static double getLaserMaxRange()
    {
        return cachedLaserMaxRange;
    }

    public static double getDefaultWorkerWeight()
    {
        return cachedDefaultWorkerWeight;
    }

    public static double getPupilWeight()
    {
        final Double explicitOverride = cachedJobWeights.get(PUPIL_JOB_ID);
        return explicitOverride != null ? explicitOverride : cachedPupilWeight;
    }

    public static double getWorkerWeight(@Nullable final ResourceLocation jobId)
    {
        if (jobId == null)
        {
            return cachedDefaultWorkerWeight;
        }
        final String key = jobId.toString().toLowerCase(Locale.ROOT);
        final Double override = cachedJobWeights.get(key);
        return override != null ? override : cachedDefaultWorkerWeight;
    }

    public static boolean isValidWeightEntry(final Object raw)
    {
        if (!(raw instanceof final String entry))
        {
            return false;
        }
        final int eq = entry.indexOf('=');
        if (eq <= 0 || eq >= entry.length() - 1)
        {
            return false;
        }
        final String idPart = entry.substring(0, eq).trim();
        final String weightPart = entry.substring(eq + 1).trim();
        if (idPart.isEmpty())
        {
            return false;
        }
        try
        {
            final double parsed = Double.parseDouble(weightPart);
            return Double.isFinite(parsed) && parsed >= 0.0 && parsed <= 1000.0;
        }
        catch (final NumberFormatException ignored)
        {
            return false;
        }
    }

    public static Map<String, Double> parseJobWeights(final List<? extends String> rawEntries)
    {
        return parseJobWeights(rawEntries, msg -> {});
    }

    public static Map<String, Double> parseJobWeights(
        final List<? extends String> rawEntries,
        final Consumer<String> onWarning)
    {
        final Map<String, Double> map = new LinkedHashMap<>();
        for (final String raw : rawEntries)
        {
            if (raw == null)
            {
                continue;
            }
            final String trimmed = raw.trim();
            if (trimmed.isEmpty())
            {
                continue;
            }
            final int eq = trimmed.indexOf('=');
            if (eq <= 0 || eq >= trimmed.length() - 1)
            {
                onWarning.accept("Ignoring malformed jobWeights entry '" + raw + "': expected 'job_id=weight'");
                continue;
            }
            final String idPart = normalizeJobId(trimmed.substring(0, eq).trim());
            final String weightPart = trimmed.substring(eq + 1).trim();
            try
            {
                final double weight = Double.parseDouble(weightPart);
                if (!Double.isFinite(weight) || weight < 0.0)
                {
                    onWarning.accept("Ignoring invalid negative/non-finite weight in '" + raw + "'");
                    continue;
                }
                map.put(idPart, Math.min(weight, 1000.0));
            }
            catch (final NumberFormatException e)
            {
                onWarning.accept("Ignoring unparseable weight in '" + raw + "'");
            }
        }
        return Collections.unmodifiableMap(map);
    }

    public static String normalizeJobId(final String rawId)
    {
        final String lower = rawId.toLowerCase(Locale.ROOT);
        return lower.contains(":") ? lower : "minecolonies:" + lower;
    }

    private static double sanitizeWeight(final double value)
    {
        if (!Double.isFinite(value) || value < 0.0)
        {
            return 0.0;
        }
        return Math.min(value, 1000.0);
    }

    private static double sanitizeRange(final double value)
    {
        if (!Double.isFinite(value))
        {
            return DEFAULT_LASER_MAX_RANGE;
        }
        return Math.max(16.0, Math.min(256.0, value));
    }
}
