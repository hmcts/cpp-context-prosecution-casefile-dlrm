# 03 — Stories

One story, one repo (`cpp-context-prosecution-casefile-dlrm`), branched from `team/libra4`. Delivered in the same
PR as DD-44070, as its own commit (second, after the LIBRA mapping table exists).

## DD-44071 — File LIBRA case material under Streamlined Forensic reports, Case Management, Witness Information, Trial Documents and Electronic Notifications

**As a** DLRM system user
**I want** migrated LIBRA case materials filed under the correct CP section
**so that** I can find them when the case is opened.

### Acceptance criteria

- **AC-1: new codes.** GIVEN a LIBRA case with materials of `fileType` `1001`-`1005`, WHEN migrated and accepted,
  THEN each `MaterialAdded`, Material upload and Progression court document carries its section (SFR, CM, WI, TD,
  END), that section's `documentTypeId`, and Case level.
- **AC-2: no regression.** All other LIBRA codes and XHIBIT unchanged; all unit tests and ITs pass.

### Tasks

| # | Task | Design ref | AC |
|---|------|-----------|----|
| T1 | Aggregate test: add `1001`-`1005` to the parameterised LIBRA test. Fails on current code | Tests | AC-1 |
| T2 | Add the five rows to `LibraSectionCodes` | Change | AC-1 |
| T3 | IT stub: add SFR, CM, WI, TD, END document-type-access rows. IT: add `1001`-`1005` to the two LIBRA maps | Tests | AC-1 |
| T4 | Run the aggregate module tests, the full unit build, `ReceiveMigratedCaseFileIT`, then the full IT suite | — | AC-2 |

### Definition of done

- T1–T4 green locally. One commit on top of DD-44070's, in the same PR against `team/libra4`.

### Out of scope

- Jury material and Private section - Jury notes (struck from the ticket). XHIBIT. Access rules for the sections.
