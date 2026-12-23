package com.tweetysadditions.config;

import com.tweetysadditions.i18n.Language;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TweetysConfigTest
{
    @Test
    void defaultsAreConfiguredProperly()
    {
        assertEquals(Language.EN, TweetysConfig.getLanguage());
        assertEquals(128.0, TweetysConfig.getLaserMaxRange());
        assertEquals(1.0, TweetysConfig.getDefaultWorkerWeight());
        assertEquals(0.5, TweetysConfig.getPupilWeight());
    }

    @Test
    void parsesDefaultJobWeightsAccurately()
    {
        final Map<String, Double> parsed = TweetysConfig.parseJobWeights(TweetysConfig.DEFAULT_JOB_WEIGHT_ENTRIES);

        assertEquals(3.0, parsed.get("minecolonies:deliveryman"));
        assertEquals(3.0, parsed.get("minecolonies:miner"));
        assertEquals(3.0, parsed.get("minecolonies:quarrier"));
        assertEquals(3.0, parsed.get("minecolonies:lumberjack"));

        assertEquals(2.0, parsed.get("minecolonies:builder"));
        assertEquals(2.0, parsed.get("minecolonies:farmer"));
        assertEquals(2.0, parsed.get("minecolonies:fisherman"));
        assertEquals(2.0, parsed.get("minecolonies:cook"));

        assertEquals(1.0, parsed.get("minecolonies:researcher"));
        assertEquals(1.0, parsed.get("minecolonies:chef"));
        assertEquals(1.0, parsed.get("minecolonies:baker"));
        assertEquals(1.0, parsed.get("minecolonies:sawmill"));
        assertEquals(1.0, parsed.get("minecolonies:stonemason"));
        assertEquals(1.0, parsed.get("minecolonies:blacksmith"));
        assertEquals(1.0, parsed.get("minecolonies:smelter"));
    }

    @Test
    void normalizesShorthandAndModdedJobIdsAndReportsWarnings()
    {
        final List<String> warnings = new ArrayList<>();
        final Map<String, Double> parsed = TweetysConfig.parseJobWeights(List.of(
            "deliveryman=4.5",
            "MyMod:CustomWorker=2.25",
            "malformed-entry",
            "negative=-1.0",
            "nan=NaN"
        ), warnings::add);

        assertEquals(2, parsed.size());
        assertEquals(4.5, parsed.get("minecolonies:deliveryman"));
        assertEquals(2.25, parsed.get("mymod:customworker"));
        assertEquals(3, warnings.size());
    }

    @Test
    void validatesWeightEntries()
    {
        assertTrue(TweetysConfig.isValidWeightEntry("minecolonies:deliveryman=3.0"));
        assertTrue(TweetysConfig.isValidWeightEntry("miner=3"));
        assertTrue(TweetysConfig.isValidWeightEntry("custommod:job=0.0"));

        assertFalse(TweetysConfig.isValidWeightEntry("noequals"));
        assertFalse(TweetysConfig.isValidWeightEntry("=3.0"));
        assertFalse(TweetysConfig.isValidWeightEntry("miner="));
        assertFalse(TweetysConfig.isValidWeightEntry("miner=-0.5"));
        assertFalse(TweetysConfig.isValidWeightEntry("miner=abc"));
        assertFalse(TweetysConfig.isValidWeightEntry(123));
    }
}
