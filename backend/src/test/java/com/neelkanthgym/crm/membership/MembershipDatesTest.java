package com.neelkanthgym.crm.membership;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class MembershipDatesTest {

    @Test
    void endDateIsStartPlusDurationMinusOneDay() {
        assertThat(MembershipDates.endDate(LocalDate.of(2026, 1, 1), 1)).isEqualTo(LocalDate.of(2026, 1, 31));
        assertThat(MembershipDates.endDate(LocalDate.of(2026, 1, 15), 3)).isEqualTo(LocalDate.of(2026, 4, 14));
        assertThat(MembershipDates.endDate(LocalDate.of(2026, 3, 10), 12)).isEqualTo(LocalDate.of(2027, 3, 9));
        assertThat(MembershipDates.endDate(LocalDate.of(2026, 1, 31), 1)).isEqualTo(LocalDate.of(2026, 2, 27));
        assertThat(MembershipDates.endDate(LocalDate.of(2024, 2, 29), 12)).isEqualTo(LocalDate.of(2025, 2, 27));
    }

    @Test
    void renewalStartsTheDayAfterAnActiveMembershipOtherwiseToday() {
        LocalDate today = LocalDate.of(2026, 6, 10);
        assertThat(MembershipDates.proposedStart(LocalDate.of(2026, 6, 20), today)).isEqualTo(LocalDate.of(2026, 6, 21));
        assertThat(MembershipDates.proposedStart(today, today)).isEqualTo(today.plusDays(1));
        assertThat(MembershipDates.proposedStart(LocalDate.of(2026, 6, 9), today)).isEqualTo(today);
        assertThat(MembershipDates.proposedStart(null, today)).isEqualTo(today);
    }
}
