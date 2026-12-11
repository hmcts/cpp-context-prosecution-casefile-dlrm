# 03 — Stories

One story, one repo (`cpp-context-prosecution-casefile-dlrm`), branched from `team/libra4`.

## DD-34174 — Store unmapped LIBRA case material under "Private section - Judges & HMCTS"

**As an** authorised HMCTS user
**I want** case material from a migrated LIBRA case that has no mapped section to be stored under "Private
section - Judges & HMCTS"
**so that** I know where to find it once the case has been migrated.

### Acceptance criteria

- **AC-1: unmapped goes to PSJH.**
  - GIVEN a LIBRA case with a material whose bundle code has no section in reference data (e.g. `0`, `18`),
  - WHEN it is migrated and accepted,
  - THEN the case is migrated, and the material's `MaterialAdded`, Material upload and Progression court document
    all carry section `PSJH` and the PSJH document type, at Defendant level, with the original `fileType` kept.
- **AC-2: mapped stays mapped.** GIVEN mapped and unmapped materials on one LIBRA case, THEN each mapped material
  keeps its own section, and only the unmapped ones go to PSJH.
- **AC-3: XHIBIT unchanged.** GIVEN an XHIBIT case, THEN a file type other than `99` is still rejected, and an
  unmapped XHIBIT code still fails as today.
- **AC-4: no PSJH in reference data.** GIVEN reference data with no PSJH section, THEN an unmapped LIBRA material
  fails as today.
- **AC-5: no regression.** All unit tests and ITs pass.

### Tasks

| # | Task | Design ref | AC |
|---|------|-----------|----|
| T1 | Aggregate tests first. Change the LIBRA `fileType 18` test to expect PSJH, and add the mapped+unmapped, no-PSJH and XHIBIT-unmapped tests. The PSJH and mapped+unmapped tests fail on current code; the no-PSJH and XHIBIT ones pin today's behaviour | C2 | AC-1–4 |
| T2 | Aggregate: add `PRIVATE_SECTION_CODE` and `sectionFor(...)`; pass the resolved section into `addMaterial` | C1 | AC-1–4 |
| T3 | IT: `shouldStoreUnmappedLibraMaterialInPrivateSectionOnAccept`, with bundles `0`, `18`, `3` and locations `33`–`35` | C3 | AC-1, AC-2 |
| T4 | Run the aggregate module tests, the full unit build, `ReceiveMigratedCaseFileIT`, then the full IT suite (`./runIntegrationTests.sh`) | — | AC-5 |

### Definition of done

- T1–T4 green locally. One squashed commit, and a PR against `team/libra4` with a short description.
- All open questions in `01-requirements.md` are resolved.

### Out of scope

- A split of unmapped material by level: DD-44055, still in analysis, handled when it is ready.
- XHIBIT, the post-migration live route, and access rules for the PSJH section.
