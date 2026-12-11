# 00 — Input Brief

> **Self-contained**: everything an SDLC stage needs for this story is in this directory.

| | |
|---|---|
| Epic | [DD-33029](https://tools.hmcts.net/jira/browse/DD-33029): Receive case material for migrated case |
| Story | [DD-34174](https://tools.hmcts.net/jira/browse/DD-34174): ANY "Unmapped" case material migrated will be stored under "Private section - Judges & HMCTS". 8 points, DLRM Sprint 70 |
| Related | DD-44055, a clone of this story: "Unmapped **defendant level**" material, status New. DD-43463, LIBRA case material happy path (delivered). DD-33262, document matching (delivered). DD-34173, IDPC not unbundled (delivered). DD-43983, unhappy path |
| Repo | `cpp-context-prosecution-casefile-dlrm` (`pcfdlrm`). Base branch `team/libra4` |

## Epic framing

DD-33029 migrates the material a LIBRA case held in Court Store into CP with the case. A LIBRA submission
(`case.json` + `manifest.json` + files) goes through the stagingdlrm Function App and stagingdlrm to
pcfdlrm. pcfdlrm maps each material's LIBRA bundle code (`fileType`) to a CP case-material section through
reference data, and uploads the material to Material. Once Progression has created the case, pcfdlrm
sends each material to Progression as a court document.

## Request (as given)

**User story**
- **As an** authorised HMCTS user
- **I want** to store case materials that are unmapped from cases migrated from Libra in the "Private section -
  Judges & HMCTS"
- **so that**, once the case has been migrated, I know where the materials are and can find them.

**Scenario 1: Document matching flow for Court Store material for migrated cases**
- GIVEN a case is being migrated from LIBRA to CP, AND it has case material stored before migration, AND this
  material is **not mapped** to a section in case materials
- WHEN the case is migrated to CP, AND the material is migrated with the case, AND it has been validated (as on
  the CP retrieve or bulk scan route) and matched to the migrated case, AND there are no other validation errors
- THEN the material is available in Case materials for the migrated case, under "Private section - Judges &
  HMCTS".

The note on access to that section says it does not change. Access is allowed to:
- Legal advisor
- Judge
- Authorised HMCTS users

**Comments**
- Simon Bartlett (2024-12-02): "This looks good".
- vijay dabas (2026-12-04): "As per Saz Ali we classify this as we do now, rest goes to hmcts private section
  assuming that is where record sheet."

## Current behaviour in pcfdlrm (`team/libra4`)

1. **Mapping.** `MigratedCaseFileHandler.getSections` (`:120-146`) builds a `cpsBundleCode → (sectionCode, section)` map:
   - start from `referencedata.query.get-all-parent-bundle-section`;
   - take each bundle's `targetSectionCode`;
   - keep the **first** document-type-access row with that section code.

   A code is left out if it has no parent bundle, no `targetSectionCode`, or no matching document-type-access row.
2. **Material.** `MigratedCaseFileAggregate.addMaterial` (`:654-676`) looks up `sections.get(migratedMaterial.getFileType())`.
   - If the code is missing, it throws `NotYetImplementedException("File type matching cps bundle code is not
     found in map")` (`:660-661`).
   - The exception is thrown inside `receiveMigratedCaseFile`, so **the whole command fails**. There is no
     `MigratedCaseFileReceived`, no rejection and no material: the case is not migrated at all.
   - `MigratedCaseFileAggregateTest.shouldThrowNotYetImplementedWhenDocumentIsNotPdf` (`:308-335`) pins this
     for a LIBRA material with `fileType 18`.
3. **Validation.** `ExhibitFiileTypeValidationRule` is the only material file-type rule. It applies to **XHIBIT
   only**, and rejects any `fileType` other than `99`. LIBRA has no file-type rule. stagingdlrm and its
   Function App pass `fileType` through without checking it.
4. **"Private section - Judges & HMCTS".**
   - In reference data it is section code `PSJH`. LIBRA bundle `99` maps to it today, as do XHIBIT court
     record sheets.
   - IT stubs: parent bundle `99 → PSJH`; document-type-access `520f6f7a-c002-11e9-a355-529269fb1662`, section
     `Private section - Judges & HMCTS`, **Defendant level**.
5. **Bundle mappings in the IT stubs.**

   | Bundle | Section code | Section | Level |
   |---|---|---|---|
   | 1 | IDPC | IDPC bundle | Defendant |
   | 2 | MCEB | Magistrates' court evidence bundle | Defendant |
   | 3 | WS | Witness Statements | Case |
   | 6 | UM | Unused material | Defendant |
   | 8 | WS | Witness Statements | Case |
   | 9 | EX | Exhibits | Case |
   | 99 | PSJH | Private section - Judges & HMCTS | Defendant |

   Bundle `0` has no target section, so it is unmapped. Any code not listed, such as `4`, `5`, `7` or
   `18`, is unmapped too.
6. **Category.**
   - `validateMaterialWithDocumentDetails` (`:748`) takes the section code, finds the document type in
     document-type-access, and from it sets `documentTypeId` and `documentCategory`.
   - A PSJH document is therefore **Defendant level**, and is attached to the case's defendants as for bundle
     99 (DD-43463 behaviour).

## Reading of the ticket

- "Unmapped" means a LIBRA material whose bundle code has no section in reference data, i.e. the code is not in
  the `getSections` map. Mapped codes keep their section ("we classify this as we do now").
- "The rest goes to the HMCTS private section": the material is filed under PSJH rather than failing the case.
- The DD-44055 clone names "unmapped **defendant level**" material. That suggests DD-34174 and DD-44055 may
  split unmapped material by level. But PSJH is Defendant level in reference data, and an unmapped code has no
  level of its own. Recorded as an open question in `01-requirements.md`.
