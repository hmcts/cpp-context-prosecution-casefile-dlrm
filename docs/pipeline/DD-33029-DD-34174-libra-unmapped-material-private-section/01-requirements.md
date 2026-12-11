# 01 — Requirements

- **Story:** DD-34174. See `00-input-brief.md`.
- **Scope:** pcfdlrm only, LIBRA only. XHIBIT is unchanged: its rule still rejects any `fileType` other than `99`.

## Finding

Today a LIBRA material with an unmapped bundle code doesn't reach any section. It throws
`NotYetImplementedException` in the aggregate, so the whole receive command fails and the case is not migrated.
The story needs a production change: an unmapped LIBRA material is filed under "Private section - Judges &
HMCTS" (`PSJH`), and the case migrates as normal.

## Gaps

| # | Gap | Evidence |
|---|-----|----------|
| G1 | An unmapped LIBRA bundle code fails the whole case instead of being filed under PSJH | `MigratedCaseFileAggregate.java:660-661`; `MigratedCaseFileAggregateTest:308-335` |
| G2 | Which reference-data row is "Private section - Judges & HMCTS". Proposed: the section that bundle `99` maps to (`PSJH`), resolved from reference data, not hard-coded ids | `getSections`; IT stubs |
| G3 | DD-44055 ("unmapped **defendant level**") suggests a split by level. **Resolved (2026-12-10):** DD-44055 is still in analysis and will be handled when it is ready. DD-34174 files all unmapped LIBRA material under PSJH | Ticket links; user |
| G4 | What happens if reference data has no PSJH section either. **Resolved (2026-12-10):** the existing exception is thrown, as today | User |

## Requirements

| ID | Requirement |
|----|-------------|
| FR-1 | For a LIBRA case, a material whose `fileType` is not in the section map is filed under the PSJH section. Its `MaterialAdded` has section code `PSJH`, the PSJH `documentTypeId`, its `documentType` ("Private section - Judges & HMCTS") and its category (Defendant level). |
| FR-2 | The material's `fileType` stays as received (the original LIBRA bundle code). Only the section changes. |
| FR-3 | The case migrates as normal. `MigratedCaseFileReceived` is raised, with no rejection. The material is uploaded to Material with ccMetadata `sectionCode PSJH`, and on accept is sent to Progression once as a court document of the PSJH document type. |
| FR-4 | Mapped LIBRA bundle codes keep their own section, unchanged ("we classify this as we do now"). |
| FR-5 | XHIBIT is unchanged. A non-`99` file type is still rejected by `ExhibitFiileTypeValidationRule` before materials are added. |
| FR-6 | PSJH is found through reference data, the same way as any mapped section, with no hard-coded ids. If reference data has no PSJH section, the existing `NotYetImplementedException` is thrown, as today (G4). |
| FR-7 | No change to access rules for the PSJH section (ticket note). pcfdlrm does not own them. |

## Acceptance criteria

- **AC-1:** GIVEN a LIBRA case with a material whose bundle code is unmapped (e.g. `0`, `4`, `18`), WHEN it is
  migrated and accepted, THEN the case is migrated, and the material is uploaded and sent to Progression under
  "Private section - Judges & HMCTS", Defendant level.
- **AC-2:** GIVEN a LIBRA case with mapped and unmapped materials together, THEN each mapped material keeps its
  own section and only the unmapped ones go to PSJH.
- **AC-3:** GIVEN an XHIBIT case with a non-`99` file type, THEN it is rejected as today.
- **AC-4:** All existing unit tests and ITs pass. The aggregate test that expects the exception for LIBRA
  `fileType 18` is changed to expect PSJH.

## Open questions (for TA/TL)

1. ~~**G3: split with DD-44055.**~~ Resolved: DD-44055 is still in analysis and will be picked up once it is
   ready. DD-34174 files all unmapped LIBRA material under PSJH.
2. ~~**G4: no PSJH in reference data.**~~ Resolved: the existing exception is thrown, as today.
3. ~~**Bundle 9 (Exhibits).**~~ Resolved: no change to Exhibits. A mapped bundle 9 keeps working as it does
   now, under its own section (FR-4).

No open questions remain.
