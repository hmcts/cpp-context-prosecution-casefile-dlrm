package uk.gov.moj.cpp.pcfdlrm.aggregate;

import java.util.Map;
import java.util.Optional;

/**
 * LIBRA material {@code fileType} to CP case-material section code, for the codes from 1001 onward that
 * reference-data parent bundle does not hold (ADR-DD-44070). Every other LIBRA code uses parent bundle.
 * Section name, id and category still come from reference-data document type access.
 */
final class LibraSectionCodes {

    private static final Map<String, String> SECTION_CODES = Map.ofEntries(
            // DD-44071
            Map.entry("1001", "SFR"),
            Map.entry("1002", "CM"),
            Map.entry("1003", "WI"),
            Map.entry("1004", "TD"),
            Map.entry("1005", "END"),
            // DD-44070
            Map.entry("1006", "CS"),
            Map.entry("1007", "KWS"),
            Map.entry("1008", "WS"),
            Map.entry("1009", "KE"),
            Map.entry("1010", "TAI"));

    private LibraSectionCodes() {
    }

    static Optional<String> sectionCodeFor(final String fileType) {
        return Optional.ofNullable(fileType).map(SECTION_CODES::get);
    }
}
