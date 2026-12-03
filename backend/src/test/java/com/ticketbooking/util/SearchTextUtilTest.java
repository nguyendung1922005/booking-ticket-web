package com.ticketbooking.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class SearchTextUtilTest {

    @ParameterizedTest
    @CsvSource({
            "TP. Hồ Chí Minh, hcm,          true",
            "TP. Hồ Chí Minh, tp hcm,       true",
            "TP. Hồ Chí Minh, Sài Gòn,      true",
            "TP. Hồ Chí Minh, SGN,          true",
            "TP. Hồ Chí Minh, Hà Nội,       false",
            "Hà Nội,          hanoi,        true",
            "Hà Nội,          HN,           true",
            "Hà Nội,          thành phố hà nội, true",
            "Đà Nẵng,         dn,           true",
            "Đà Lạt,          dalat,        true",
            "Đà Lạt,          da nang,      false",
            "Sa Pa,           sapa,         true",
            "Huế,             hcm,          false"
    })
    void matchesLocationUnderstandsAccentsAliasesAndAirportCodes(String candidate, String query, boolean expected) {
        assertThat(SearchTextUtil.matchesLocation(candidate, SearchTextUtil.normalize(query))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "Vietnam Airlines VN210 Hà Nội TP. Hồ Chí Minh, airlines vietnam, true",
            "Vietnam Airlines VN210 Hà Nội TP. Hồ Chí Minh, vn210 hcm,        true",
            "Vietnam Airlines VN210 Hà Nội TP. Hồ Chí Minh, vietjet hcm,      false",
            "Xe Khách Phương Trang FUTA Đà Lạt,             phuong trang,     true"
    })
    void matchesAllTokensRequiresEveryWordInAnyOrder(String haystack, String keyword, boolean expected) {
        assertThat(SearchTextUtil.matchesAllTokens(haystack, SearchTextUtil.normalize(keyword))).isEqualTo(expected);
    }
}
