# 03 — Stories

One story, one repo (`cpp-context-prosecution-casefile-dlrm`), branched from `team/libra4`. Delivered in the same
PR as DD-44071, as its own commit (first).

## DD-44070 — File LIBRA case material under Case Summary, Key witness Statements, Witness Statements, Key Exhibits and Transcripts ABE interviews

**As a** DLRM system user
**I want** migrated LIBRA case materials filed under the correct CP section
**so that** I can find them when the case is opened.

### Acceptance criteria

- **AC-1: new codes.** GIVEN a LIBRA case with materials of `fileType` `1006`-`1010`, WHEN migrated and accepted,
  THEN each `MaterialAdded`, Material upload and Progression court document carries its section (CS, KWS, WS, KE,
  TAI), that section's `documentTypeId`, and Case level.
- **AC-2: existing codes use parent bundle.** GIVEN a LIBRA case, THEN `fileType` `1, 2, 3, 6, 8, 9` resolve to
  IDPC, MCEB, WS, UM, WS, EX from parent bundle, and to PSJH if parent bundle has no row.
- **AC-3: existing LIBRA codes unchanged.** `1, 2, 3, 6, 8, 9` keep their section; `0, 4, 5, 7, 10-22, 99` and
  unknown codes go to PSJH (DD-34174 tests and IT unchanged).
- **AC-4: missing section.** GIVEN a table code whose section is not in document type access, THEN it goes to PSJH.
- **AC-5: XHIBIT unchanged.**
- **AC-6: no regression.** All unit tests and ITs pass.

### Tasks

| # | Task | Design ref | AC |
|---|------|-----------|----|
| T1 | Aggregate tests first: parameterised `1006`-`1010` fail on current code; `1, 2, 3, 6, 8, 9` from parent bundle and missing-section → PSJH guard existing behaviour | Tests | AC-1, AC-2, AC-4 |
| T2 | Add `LibraSectionCodes`; use it in the LIBRA branch of `sectionFor` | Change 1-2 | AC-1–5 |
| T3 | IT stub: add CS, KWS, KE, TAI document-type-access rows. IT: add `1006`-`1010` to the two LIBRA maps (`Map.ofEntries`) | Tests | AC-1, AC-3 |
| T4 | Run the aggregate module tests, the full unit build, `ReceiveMigratedCaseFileIT`, then the full IT suite (`./runIntegrationTests.sh`) | — | AC-6 |

### Definition of done

- T1–T4 green locally. One commit, then DD-44071's commit, then one PR against `team/libra4`.

### Out of scope

- Indictment and Exhibits (struck from the ticket). XHIBIT. Access rules for the sections.
