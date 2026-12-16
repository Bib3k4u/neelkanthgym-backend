package com.neelkanthgym.crm.importer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AmountParsingTest {

    @Test
    void parsesRupeesIntoPaise() {
        assertThat(ImportService.parseRupees("1500")).isEqualTo(150000L);
        assertThat(ImportService.parseRupees("1,500")).isEqualTo(150000L);
        assertThat(ImportService.parseRupees("₹1,499.50")).isEqualTo(149950L);
        assertThat(ImportService.parseRupees("Rs. 2000")).isEqualTo(200000L);
        assertThat(ImportService.parseRupees("12abc")).isNull();
        assertThat(ImportService.parseRupees("-5")).isNull();
        assertThat(ImportService.parseRupees("1.234")).isNull();
    }
}
