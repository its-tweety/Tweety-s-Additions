package com.tweetysadditions.i18n;

import com.tweetysadditions.config.TweetysConfig;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.CitizenCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessagesTest
{
    @Test
    void defaultLanguageIsEnglish()
    {
        assertEquals(Language.EN, TweetysConfig.getLanguage());
        assertEquals(Language.EN, Language.fromString(null));
        assertEquals(Language.EN, Language.fromString("en"));
        assertEquals(Language.EN, Language.fromString("EN"));
        assertEquals(Language.IT, Language.fromString("it"));
        assertEquals(Language.IT, Language.fromString("Italian"));
    }

    @Test
    void englishAndItalianMessagesAreDistinctAndFormatted()
    {
        final String enHeader = Messages.previewHeader(Language.EN, "Avalon", 1);
        final String itHeader = Messages.previewHeader(Language.IT, "Avalon", 1);
        assertTrue(enHeader.contains("Preview") && enHeader.contains("Avalon"));
        assertTrue(itHeader.contains("Anteprima") && itHeader.contains("Avalon"));
        assertNotEquals(enHeader, itHeader);

        final String enHouses = Messages.switchedHousesToManual(Language.EN, 5, 2);
        final String itHouses = Messages.switchedHousesToManual(Language.IT, 5, 2);
        assertTrue(enHouses.contains("5") && enHouses.contains("2") && enHouses.contains("Manual"));
        assertTrue(itHouses.contains("5") && itHouses.contains("2") && itHouses.contains("Manual"));
        assertNotEquals(enHouses, itHouses);

        final String enDist = Messages.weightedDistanceBeforeAfter(Language.EN, 80.0, 40.0, 50.0);
        final String itDist = Messages.weightedDistanceBeforeAfter(Language.IT, 80.0, 40.0, 50.0);
        assertTrue(enDist.contains("blocks") && enDist.contains("-50.0%"));
        assertTrue(itDist.contains("blocchi") && itDist.contains("-50.0%"));

        assertEquals("unemployed", Messages.roleDisplayLabel(Language.EN, CitizenCategory.UNEMPLOYED_ADULT, "unemployed"));
        assertEquals("disoccupato", Messages.roleDisplayLabel(Language.IT, CitizenCategory.UNEMPLOYED_ADULT, "unemployed"));
        assertEquals("pupil", Messages.roleDisplayLabel(Language.EN, CitizenCategory.PUPIL, "pupil"));
        assertEquals("alunno", Messages.roleDisplayLabel(Language.IT, CitizenCategory.PUPIL, "pupil"));
    }
}
