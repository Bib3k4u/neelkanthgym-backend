package com.neelkanthgym.crm.importer;

import com.neelkanthgym.crm.plan.PricingService.PlanInfo;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Works out which plan a typed or pasted plan label means: its exact name ("Quarterly"), or its length in
 * months ("3 months", "3m", "6 month", "1 year", "annual").
 */
final class PlanMatcher {

    sealed interface Match permits Found, NotFound, Ambiguous {
    }

    record Found(PlanInfo plan) implements Match {
    }

    record NotFound(String hint) implements Match {
    }

    record Ambiguous(List<PlanInfo> plans) implements Match {
    }

    private static final Pattern MONTHS = Pattern.compile("(\\d{1,2})\\s*(?:m|mo|mon|mos|mnth|mnths|month|months)\\b");
    private static final Pattern YEARS = Pattern.compile("(\\d{1,2})\\s*(?:y|yr|yrs|year|years)\\b");
    private static final Map<String, Integer> WORDS = Map.ofEntries(
            Map.entry("monthly", 1), Map.entry("quarterly", 3), Map.entry("halfyearly", 6), Map.entry("halfyear", 6),
            Map.entry("semiannual", 6), Map.entry("yearly", 12), Map.entry("annual", 12), Map.entry("annually", 12),
            Map.entry("one month", 1), Map.entry("three months", 3), Map.entry("six months", 6), Map.entry("twelve months", 12),
            Map.entry("one year", 12));

    private PlanMatcher() {
    }

    static Match match(String text, List<PlanInfo> plans) {
        if (text == null || text.isBlank()) {
            return new NotFound("Enter a plan");
        }
        String squashed = squash(text);
        for (PlanInfo plan : plans) {
            if (squash(plan.name()).equals(squashed)) {
                return new Found(plan);
            }
        }
        Integer months = monthsIn(text);
        if (months == null) {
            return new NotFound("No plan called \"" + text.trim() + "\"");
        }
        List<PlanInfo> sameLength = plans.stream().filter(p -> p.durationMonths() == months).toList();
        if (sameLength.size() == 1) {
            return new Found(sameLength.get(0));
        }
        if (sameLength.isEmpty()) {
            return new NotFound("There is no " + months + "-month plan");
        }
        return new Ambiguous(sameLength);
    }

    private static Integer monthsIn(String text) {
        String lower = text.toLowerCase(Locale.ROOT).trim().replaceAll("[-_/]+", " ").replaceAll("\\s+", " ");
        Integer word = WORDS.get(lower);
        if (word == null) {
            word = WORDS.get(lower.replace(" ", ""));
        }
        if (word != null) {
            return word;
        }
        Matcher m = MONTHS.matcher(lower);
        if (m.find()) {
            return Integer.parseInt(m.group(1));
        }
        Matcher y = YEARS.matcher(lower);
        if (y.find()) {
            return Integer.parseInt(y.group(1)) * 12;
        }
        if (lower.matches("\\d{1,2}")) {
            return Integer.parseInt(lower);
        }
        return null;
    }

    private static String squash(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
