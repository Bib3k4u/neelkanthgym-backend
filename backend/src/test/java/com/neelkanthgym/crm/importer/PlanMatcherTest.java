package com.neelkanthgym.crm.importer;

import static org.assertj.core.api.Assertions.assertThat;

import com.neelkanthgym.crm.plan.PricingService.PlanInfo;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlanMatcherTest {

    private static final PlanInfo MONTHLY = new PlanInfo(UUID.randomUUID(), "Monthly", 1);
    private static final PlanInfo QUARTERLY = new PlanInfo(UUID.randomUUID(), "Quarterly", 3);
    private static final PlanInfo HALF = new PlanInfo(UUID.randomUUID(), "Half-yearly", 6);
    private static final PlanInfo YEARLY = new PlanInfo(UUID.randomUUID(), "Yearly", 12);
    private static final List<PlanInfo> PLANS = List.of(MONTHLY, QUARTERLY, HALF, YEARLY);

    private static PlanInfo found(String text) {
        var m = PlanMatcher.match(text, PLANS);
        assertThat(m).as(text).isInstanceOf(PlanMatcher.Found.class);
        return ((PlanMatcher.Found) m).plan();
    }

    @Test
    void matchesByNameLengthOrCommonWords() {
        assertThat(found("Monthly")).isEqualTo(MONTHLY);
        assertThat(found("  quarterly ")).isEqualTo(QUARTERLY);
        assertThat(found("Half yearly")).isEqualTo(HALF);
        assertThat(found("half-yearly")).isEqualTo(HALF);
        for (String text : new String[] {"1 month", "1month", "1 M", "1m", "one month"}) {
            assertThat(found(text)).as(text).isEqualTo(MONTHLY);
        }
        for (String text : new String[] {"3 months", "3 Month", "3m", "3 mo"}) {
            assertThat(found(text)).as(text).isEqualTo(QUARTERLY);
        }
        assertThat(found("6 months")).isEqualTo(HALF);
        assertThat(found("12 months")).isEqualTo(YEARLY);
        assertThat(found("1 year")).isEqualTo(YEARLY);
        assertThat(found("annual")).isEqualTo(YEARLY);
        assertThat(found("12")).isEqualTo(YEARLY);
    }

    @Test
    void reportsUnknownAndAmbiguousLabels() {
        assertThat(PlanMatcher.match("gold", PLANS)).isInstanceOf(PlanMatcher.NotFound.class);
        assertThat(PlanMatcher.match("", PLANS)).isInstanceOf(PlanMatcher.NotFound.class);
        assertThat(PlanMatcher.match("9 months", PLANS)).isInstanceOf(PlanMatcher.NotFound.class);
        List<PlanInfo> twoMonthlies = List.of(MONTHLY, new PlanInfo(UUID.randomUUID(), "Couple Monthly", 1));
        assertThat(PlanMatcher.match("1 month", twoMonthlies)).isInstanceOf(PlanMatcher.Ambiguous.class);
        assertThat(PlanMatcher.match("monthly", twoMonthlies)).isInstanceOf(PlanMatcher.Found.class);
    }
}
