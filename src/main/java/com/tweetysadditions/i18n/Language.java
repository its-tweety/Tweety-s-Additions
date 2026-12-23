package com.tweetysadditions.i18n;

import java.util.Locale;

/**
 * Supported server-side chat output languages.
 */
public enum Language
{
    EN,
    IT;

    public static Language fromString(final String raw)
    {
        if (raw == null)
        {
            return EN;
        }
        final String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("it") || normalized.equals("it_it") || normalized.equals("italian") || normalized.equals("italiano"))
        {
            return IT;
        }
        return EN;
    }
}
