# 02 — Design

- **Story:** DD-34174. Inputs: `00-input-brief.md`, `01-requirements.md`.
- **Shape:** one production change in the aggregate, plus tests. No schema, subscription, event or RAML change.
  No ADR: this is a fallback inside existing document matching.

## Flow

```mermaid
sequenceDiagram
    participant IT as ReceiveMigratedCaseFileIT
    participant H as MigratedCaseFileHandler
    participant A as MigratedCaseFileAggregate
    participant M as material (WireMock + simulated reply)
    participant PR as progression (WireMock)

    IT->>H: receive-migrated-case-file (LIBRA, bundle 0 + bundle 18 + bundle 3)
    H->>A: sections map (bundle → section), document-type-access list
    Note over A: bundle 3 → WS (mapped, unchanged)<br/>bundle 0 / 18 → not in map → PSJH (new)
    A-->>IT: material-added ×3 (two with sectionCode PSJH, fileType kept)
    A->>M: upload-file ×3 (ccMetadata.sectionCode PSJH for the unmapped two)
    IT->>A: material.material-added (echo) ×3, accept
    A->>PR: add-court-document ×3 (PSJH document type, Defendant level, for the unmapped two)
```

## Changes

### C1 — Aggregate: an unmapped LIBRA material falls back to PSJH

`MigratedCaseFileAggregate`:

1. Add the constant `PRIVATE_SECTION_CODE = "PSJH"` ("Private section - Judges & HMCTS").
2. Add a private method that resolves a material's section:

   ```java
   private ImmutablePair<String, String> sectionFor(final MigratedMaterial migratedMaterial,
                                                    final Map<String, ImmutablePair<String, String>> sections,
                                                    final List<DocumentTypeAccessReferenceData> documentTypeAccessList,
                                                    final boolean libra)
   ```

   - The material's `fileType` is in `sections`: return that section, as today.
   - Otherwise, for LIBRA: return the first document-type-access row with section code `PSJH`, as
     `(sectionCode, section)`. This is the same "first match" rule `MigratedCaseFileHandler.getSections` uses.
   - Otherwise, i.e. XHIBIT, or LIBRA with no PSJH in reference data: throw the existing
     `NotYetImplementedException("File type matching cps bundle code is not found in map")` unchanged (FR-6, G4: confirmed).
3. `addMaterial` takes the resolved section as an `ImmutablePair<String, String> section` in place of the
   `sections` map. It uses `section.right` as the material's `documentType` and `section.left` as its section
   code. That also removes the second `sections.get(...)` lookup on `:669`. `material.fileType` stays as the
   received bundle code (FR-2).
4. The material loop in `receiveMigratedCaseFile` calls `sectionFor(...)` inside the existing lambda, passing
   `isLibra(receiveMigratedCaseFile)`. All the branching stays in `sectionFor`, so it adds no cognitive
   complexity to `receiveMigratedCaseFile`; Sonar's limit is 15.

Why the aggregate, and why look up by section code:
- **Not the handler.** `getSections` is a code → section map with no notion of a default. The fallback needs
  the source system, which the aggregate already knows.
- **Not `sections.get("99")`.** That would tie unmapped material to bundle 99 existing in reference data. The
  ticket names the section, not the bundle.
- **The rest follows unchanged.** `validateMaterialWithDocumentDetails` already finds the document type from
  the section name: `documentTypeId 520f…`, category Defendant level. So `MaterialAdded`, the Material upload
  and the Progression court document all carry PSJH (FR-1, FR-3).

### C2 — Aggregate unit tests (`MigratedCaseFileAggregateTest`)

The fixture's sections map and document-type-access list already contain PSJH (`:902`, `:914-917`).

| Test | Change |
|---|---|
| `shouldThrowNotYetImplementedWhenDocumentIsNotPdf` (LIBRA, `fileType 18`) | Rename to `shouldFileUnmappedLibraMaterialUnderPrivateSection`, and assert one `MaterialAdded` with section code `PSJH`, documentType "Private section - Judges & HMCTS", documentTypeId `d2d2d2d2-…`, Defendant level, `material.fileType` `18`. It no longer throws (AC-4) |
| New `shouldKeepMappedLibraSectionAlongsideUnmappedMaterial` | One mapped bundle and one unmapped bundle (`18`). The mapped one keeps its own section; the unmapped one is `PSJH` (AC-2, FR-4) |
| New `shouldStillThrowForUnmappedLibraMaterialWhenNoPrivateSectionInReferenceData` | Document-type-access list without PSJH. The existing exception and message are still thrown (FR-6) |
| New `shouldStillThrowForUnmappedXhibitMaterial` | XHIBIT, `fileType 99`, with `99` removed from the sections map, so it passes the XHIBIT rule but is unmapped. Still throws: no fallback for XHIBIT (FR-5) |

### C3 — IT (`ReceiveMigratedCaseFileIT`)

Add `shouldStoreUnmappedLibraMaterialInPrivateSectionOnAccept`. It follows the shape of
`shouldStoreLibraIdpcBundleWholeInIdpcSectionOnAccept` (DD-34173).

- **Payload:** LIBRA, one defendant, three materials:
  - bundle `0`: in parent-bundle reference data with no target section, so unmapped;
  - bundle `18`: not in reference data at all;
  - bundle `3`: mapped (WS, Case level).
- **Upload locations:** unique, `http://inazure/secrets/33`–`35`.
- **Assertions:**
  - The case is received with no rejection, and `MaterialAdded` is raised ×3.
  - For bundles `0` and `18`:
    - section code `PSJH`;
    - `documentType` "Private section - Judges & HMCTS";
    - `documentTypeId` `520f6f7a-c002-11e9-a355-529269fb1662`;
    - Defendant level;
    - `material.fileType` is the received code.
  - For bundle `3`: section `WS`, Case level, as today.
  - `uploadFileRequestsFor(location, 1)`: for the two unmapped materials, `_metadata.ccMetadata.sectionCode`
    is `PSJH`.
  - Echo each material, accept, and consume each `material-ready-for-court-document`. This is the
    shared-consumer gotcha: every LIBRA IT that accepts must drain its events.
  - `addCourtDocumentRequestsByMaterialIdFor(caseId, 3)`:
    - the two unmapped materials have `documentTypeId 520f…` and `defendantDocument.defendants = [defendantId]`;
    - bundle `3` is case level, as today.
- **Map:** add `"PSJH" → 520f…` next to `LIBRA_BUNDLE_DOCUMENT_TYPE_IDS`, as a named constant
  `PRIVATE_SECTION_DOCUMENT_TYPE_ID`. Don't add `0` or `18` to the accepted-bundle maps, which other tests
  iterate over.

### Not changed

- `MigratedCaseFileHandler.getSections`, reference data stubs, the event processor, schemas.
- `ExhibitFiileTypeValidationRule`, so XHIBIT still rejects any file type other than `99` (AC-3).
- Access to the PSJH section, which Progression and the UI own (FR-7).

## Risks

| Risk | Mitigation |
|---|---|
| An IT left with an unmapped LIBRA bundle that expects a failure | Searched: only the aggregate unit test does, and C2 changes it |
| Two document-type-access rows with section code PSJH in production | First match, as `getSections` does for mapped codes |
| DD-44055 (in analysis) later splits unmapped material by level | The fallback sits in one method (`sectionFor`), so a level rule can be added there |
| Sonar cognitive complexity in `receiveMigratedCaseFile` / `addMaterial` | Branching lives in `sectionFor`. Run Sonar locally if available; otherwise check the PR gate |
