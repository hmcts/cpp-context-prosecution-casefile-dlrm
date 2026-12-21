package uk.gov.moj.cpp.pcfdlrm.aggregate;

import java.util.Map;
import java.util.Optional;

/**
 * LIBRA material {@code fileType} to CP case-material section code (ADR-DD-44070). LIBRA does not use
 * reference-data parent bundle, so this table holds every LIBRA code. Section name, id and category
 * still come from reference-data document type access.
 */
final class LibraSectionCodes {

    private static final String PRIVATE_SECTION = "PSJH";

    private static final Map<String, String> SECTION_CODES = Map.ofEntries(
            Map.entry("0", PRIVATE_SECTION),
            Map.entry("1", "IDPC"),
            Map.entry("2", "MCEB"),
            Map.entry("3", "WS"),
            Map.entry("4", PRIVATE_SECTION),
            Map.entry("5", PRIVATE_SECTION),
            Map.entry("6", "UM"),
            Map.entry("7", PRIVATE_SECTION),
            Map.entry("8", "WS"),
            Map.entry("9", "EX"),
            Map.entry("10", PRIVATE_SECTION),
            Map.entry("11", PRIVATE_SECTION),
            Map.entry("12", PRIVATE_SECTION),
            Map.entry("13", PRIVATE_SECTION),
            Map.entry("14", PRIVATE_SECTION),
            Map.entry("15", PRIVATE_SECTION),
            Map.entry("16", PRIVATE_SECTION),
            Map.entry("17", PRIVATE_SECTION),
            Map.entry("18", PRIVATE_SECTION),
            Map.entry("19", PRIVATE_SECTION),
            Map.entry("20", PRIVATE_SECTION),
            Map.entry("21", PRIVATE_SECTION),
            Map.entry("22", PRIVATE_SECTION),
            Map.entry("99", PRIVATE_SECTION),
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
