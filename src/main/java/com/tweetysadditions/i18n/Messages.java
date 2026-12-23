package com.tweetysadditions.i18n;

import com.tweetysadditions.config.TweetysConfig;
import com.tweetysadditions.feature.movingcompany.OptimizationPlan.CitizenCategory;

import java.util.Locale;

/**
 * Server-side localized message catalog (English default, Italian optional).
 */
public final class Messages
{
    private Messages()
    {
    }

    public static Language currentLanguage()
    {
        return TweetysConfig.getLanguage();
    }

    public static boolean isItalian(final Language lang)
    {
        return lang == Language.IT;
    }

    // --- Authorization & Command Errors ---

    public static String errOnlyOpsCanSpecifyColonyId(final Language lang)
    {
        return isItalian(lang)
            ? "[Moving Company] Solo gli OP del server possono specificare l'ID della colonia."
            : "[Moving Company] Only server OPs can specify a colony ID.";
    }

    public static String errColonyNotFound(final Language lang, final int colonyId)
    {
        return isItalian(lang)
            ? "[Moving Company] Nessuna colonia trovata con ID #" + colonyId + "."
            : "[Moving Company] No colony found with ID #" + colonyId + ".";
    }

    public static String errConsoleRequiresColonyId(final Language lang)
    {
        return isItalian(lang)
            ? "[Moving Company] Dalla console server devi specificare l'ID della colonia: /movingcompany preview <colonyId> oppure /movingcompany apply <colonyId> [forceManual]."
            : "[Moving Company] From the server console you must specify a colony ID: /movingcompany preview <colonyId> or /movingcompany apply <colonyId> [forceManual].";
    }

    public static String errNotInsideColony(final Language lang)
    {
        return isItalian(lang)
            ? "[Moving Company] Non ti trovi all'interno di alcuna colonia."
            : "[Moving Company] You are not standing inside any colony.";
    }

    public static String errPermissionDenied(final Language lang, final String colonyName)
    {
        return isItalian(lang)
            ? "[Moving Company] Permesso negato: devi essere Owner o Officer della colonia '" + colonyName + "' (oppure OP del server)."
            : "[Moving Company] Permission denied: you must be an Owner or Officer of colony '" + colonyName + "' (or a server OP).";
    }

    public static String errAutoHousingBlocked(final Language lang, final String colonyName, final int colonyId, final String forceCommand)
    {
        return isItalian(lang)
            ? "[Moving Company] La colonia '" + colonyName + "' (#" + colonyId + ") è in modalità alloggi Automatic.\n"
              + "Nessuna modifica applicata. Imposta Housing Assignment Mode su Manual nel Town Hall, oppure esegui:\n"
              + "  " + forceCommand
            : "[Moving Company] Colony '" + colonyName + "' (#" + colonyId + ") is set to Automatic housing mode.\n"
              + "No changes were made. Switch Housing Assignment Mode to Manual in the Town Hall, or run:\n"
              + "  " + forceCommand;
    }

    // --- Preview & Apply Headers / Labels ---

    public static String previewHeader(final Language lang, final String colonyName, final int colonyId)
    {
        return isItalian(lang)
            ? "=== [Moving Company] Anteprima — " + colonyName + " (#" + colonyId + ") ==="
            : "=== [Moving Company] Preview — " + colonyName + " (#" + colonyId + ") ===";
    }

    public static String applyHeader(final Language lang, final String colonyName, final int colonyId)
    {
        return isItalian(lang)
            ? "=== [Moving Company] Ottimizzazione Applicata — " + colonyName + " (#" + colonyId + ") ==="
            : "=== [Moving Company] Optimization Applied — " + colonyName + " (#" + colonyId + ") ===";
    }

    public static String labelHousingMode(final Language lang)
    {
        return isItalian(lang) ? "Modalità alloggi: " : "Housing mode: ";
    }

    public static String valueHousingModeAuto(final Language lang)
    {
        return isItalian(lang)
            ? "Automatic (richiederà 'apply forceManual')"
            : "Automatic (requires 'apply forceManual')";
    }

    public static String valueHousingModeManual(final Language lang)
    {
        return "Manual";
    }

    public static String citizensBreakdown(
        final Language lang,
        final int totalEligible,
        final int workers,
        final int pupils,
        final int unemployedAdults,
        final int nonPupilChildren,
        final int excludedGuards,
        final int excludedLocked)
    {
        return isItalian(lang)
            ? String.format(Locale.ROOT,
                "Cittadini eleggibili: %d (lavoratori: %d, alunni: %d, disoccupati: %d, bambini non a scuola: %d) | Esclusi: %d guardie/work-at-home, %d in case LOCKED",
                totalEligible, workers, pupils, unemployedAdults, nonPupilChildren, excludedGuards, excludedLocked)
            : String.format(Locale.ROOT,
                "Eligible citizens: %d (workers: %d, pupils: %d, unemployed: %d, non-school children: %d) | Excluded: %d guards/work-at-home, %d in LOCKED houses",
                totalEligible, workers, pupils, unemployedAdults, nonPupilChildren, excludedGuards, excludedLocked);
    }

    public static String labelAvailableBeds(final Language lang)
    {
        return isItalian(lang) ? "Letti disponibili: " : "Available beds: ";
    }

    public static String availableBedsValue(
        final Language lang,
        final int totalBeds,
        final int totalHouses,
        final int lockedModules,
        final int lockedBeds)
    {
        if (isItalian(lang))
        {
            final String base = totalBeds + " in " + totalHouses + " abitazioni civili";
            return lockedModules > 0
                ? base + " (escluse " + lockedModules + " case LOCKED, " + lockedBeds + " letti)"
                : base;
        }
        final String base = totalBeds + " across " + totalHouses + " civilian residences";
        return lockedModules > 0
            ? base + " (excluding " + lockedModules + " LOCKED houses, " + lockedBeds + " beds)"
            : base;
    }

    public static String labelCitizensToMove(final Language lang)
    {
        return isItalian(lang) ? "Coloni da spostare: " : "Citizens to move: ";
    }

    public static String labelCitizensMoved(final Language lang)
    {
        return isItalian(lang) ? "Coloni spostati: " : "Citizens moved: ";
    }

    public static String labelWeightedAvgDistance(final Language lang)
    {
        return isItalian(lang) ? "Distanza media pesata: " : "Weighted avg distance: ";
    }

    public static String weightedDistanceNA(final Language lang)
    {
        return isItalian(lang)
            ? "Distanza media pesata: N/D (nessun lavoratore/alunno con peso > 0 alloggiato)."
            : "Weighted avg distance: N/A (no housed worker/pupil with weight > 0).";
    }

    public static String weightedDistanceBeforeAfter(
        final Language lang,
        final double before,
        final double after,
        final double improvementPct)
    {
        final String sign = improvementPct >= 0.0 ? "-" : "+";
        final String unit = isItalian(lang) ? "blocchi" : "blocks";
        return String.format(Locale.ROOT, "%.1f -> %.1f %s (%s%.1f%%)", before, after, unit, sign, Math.abs(improvementPct));
    }

    public static String weightedDistanceNewlyHoused(final Language lang, final double after)
    {
        return isItalian(lang)
            ? String.format(Locale.ROOT, "N/D -> %.1f blocchi", after)
            : String.format(Locale.ROOT, "N/A -> %.1f blocks", after);
    }

    public static String weightedDistanceNoBeds(final Language lang, final double before)
    {
        return isItalian(lang)
            ? String.format(Locale.ROOT, "%.1f -> N/D (nessun letto disponibile)", before)
            : String.format(Locale.ROOT, "%.1f -> N/A (no beds available)", before);
    }

    public static String previouslyHomelessWorkersSuffix(final Language lang, final int count)
    {
        return isItalian(lang)
            ? " [" + count + " lavoratori prima senzatetto]"
            : " [" + count + " workers previously homeless]";
    }

    public static String noteAutoOverrideHouses(final Language lang, final int count)
    {
        return isItalian(lang)
            ? "Nota: " + count + " abitazioni hanno HiringMode locale su AUTO (usa 'apply forceManual' per impostare su Manual tutte le case non LOCKED)."
            : "Note: " + count + " residences have per-building HiringMode set to AUTO (use 'apply forceManual' to switch all non-LOCKED houses to Manual).";
    }

    public static String topMovesHeader(final Language lang)
    {
        return isItalian(lang) ? "Spostamenti principali:" : "Top moves:";
    }

    public static String moreMovesFooter(final Language lang, final int remaining)
    {
        return isItalian(lang)
            ? "  ... e altri " + remaining + " spostamenti."
            : "  ... and " + remaining + " more moves.";
    }

    public static String fillerOnlyMoves(final Language lang, final int count)
    {
        return isItalian(lang)
            ? "  (" + count + " spostamenti di riempimento per disoccupati/bambini senza scuola)"
            : "  (" + count + " filler moves for unemployed adults / non-school children)";
    }

    public static String dryRunFooter(final Language lang)
    {
        return isItalian(lang)
            ? "(Dry-run: nessuna modifica applicata alla colonia.)"
            : "(Dry-run: no changes were applied to the colony.)";
    }

    public static String switchedColonyToManual(final Language lang)
    {
        return isItalian(lang)
            ? "Modalità alloggi colonia commutata da Automatic -> Manual (forceManual)."
            : "Switched colony housing mode from Automatic -> Manual (forceManual).";
    }

    public static String switchedHousesToManual(final Language lang, final int count, final int lockedCount)
    {
        if (isItalian(lang))
        {
            return lockedCount > 0
                ? "Impostate " + count + " abitazioni su Manual (" + lockedCount + " case LOCKED invariate)."
                : "Impostate " + count + " abitazioni su Manual (tutte le case non LOCKED).";
        }
        return lockedCount > 0
            ? "Set " + count + " residences to Manual mode (" + lockedCount + " LOCKED houses untouched)."
            : "Set " + count + " residences to Manual mode (all non-LOCKED houses).";
    }

    public static String respectedLockedHouses(final Language lang, final int lockedModules, final int lockedResidents)
    {
        return isItalian(lang)
            ? "Rispettate " + lockedModules + " abitazioni LOCKED (" + lockedResidents + " residenti invariati)."
            : "Respected " + lockedModules + " LOCKED residences (" + lockedResidents + " residents untouched).";
    }

    public static String warnFailedAssignments(final Language lang, final int failed)
    {
        return isItalian(lang)
            ? "Attenzione: " + failed + " assegnazioni non riuscite (controlla il log server)."
            : "Warning: " + failed + " assignments failed (check the server log).";
    }

    public static String homelessSummaryHeader(
        final Language lang,
        final boolean isPreview,
        final int homelessCount,
        final int totalBeds,
        final int totalEligible)
    {
        if (isItalian(lang))
        {
            final String verb = isPreview ? "resterebbero" : "sono rimasti";
            return "Sovrannumero: " + homelessCount + " cittadini " + verb
                + " senza letto (letti disponibili: " + totalBeds + ", cittadini eleggibili: " + totalEligible + "):";
        }
        final String verb = isPreview ? "would remain" : "remained";
        return "Overcapacity: " + homelessCount + " citizens " + verb
            + " without a bed (available beds: " + totalBeds + ", eligible citizens: " + totalEligible + "):";
    }

    public static String homelessEntry(final Language lang, final String citizenName, final String roleLabel, final double weight)
    {
        return isItalian(lang)
            ? String.format(Locale.ROOT, "  - %s (%s, peso %.1f)", citizenName, roleLabel, weight)
            : String.format(Locale.ROOT, "  - %s (%s, weight %.1f)", citizenName, roleLabel, weight);
    }

    public static String homelessMoreFooter(final Language lang, final int extra)
    {
        return isItalian(lang)
            ? "  ... e altri " + extra + " cittadini senza letto."
            : "  ... and " + extra + " more citizens without a bed.";
    }

    public static String moveDistanceText(
        final Language lang,
        final boolean hadHome,
        final boolean hasTarget,
        final double beforeDist,
        final double afterDist)
    {
        final String homelessWord = isItalian(lang) ? "senzatetto" : "homeless";
        final String unit = isItalian(lang) ? "bl" : "blk";
        if (!hadHome && hasTarget)
        {
            return String.format(Locale.ROOT, "%s -> %.1f %s", homelessWord, afterDist, unit);
        }
        if (hadHome && !hasTarget)
        {
            return String.format(Locale.ROOT, "%.1f %s -> %s", beforeDist, unit, homelessWord);
        }
        return String.format(Locale.ROOT, "%.1f -> %.1f %s", beforeDist, afterDist, unit);
    }

    public static String homelessTargetLabel(final Language lang)
    {
        return isItalian(lang) ? "senzatetto" : "homeless";
    }

    public static String roleDisplayLabel(final Language lang, final CitizenCategory category, final String rawRoleLabel)
    {
        if (!isItalian(lang))
        {
            return rawRoleLabel;
        }
        return switch (category)
        {
            case UNEMPLOYED_ADULT -> "disoccupato";
            case CHILD_NO_SCHOOL -> "bambino";
            case PUPIL -> "alunno";
            case WORKER -> rawRoleLabel;
        };
    }
}
