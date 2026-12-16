package com.neelkanthgym.crm.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.PhoneNumbers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumbersTest {

    @ParameterizedTest
    @ValueSource(strings = {"9810642646", "98106 42646", "09810642646", "+91 98106-42646", "919810642646", "0091 9810642646"})
    void indianNumbersNormaliseToTheSameValue(String raw) {
        assertThat(PhoneNumbers.normalize(raw)).isEqualTo("+919810642646");
    }

    @Test
    void internationalNumbersKeepTheirPrefix() {
        assertThat(PhoneNumbers.normalize("+1 (415) 555-2671")).isEqualTo("+14155552671");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "12345", "5810642646", "abcdefghij", "+0123456789", "+91 12345", "98106426461234"})
    void invalidNumbersAreRejected(String raw) {
        assertThatThrownBy(() -> PhoneNumbers.normalize(raw)).isInstanceOf(ApiException.class);
    }

    @Test
    void nullIsRejected() {
        assertThatThrownBy(() -> PhoneNumbers.normalize(null)).isInstanceOf(ApiException.class);
    }
}
