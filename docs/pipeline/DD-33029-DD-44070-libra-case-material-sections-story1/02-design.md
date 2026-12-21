# 02 — Design

- **Story:** DD-44070. See `01-requirements.md`.
- **ADR:** `docs/pipeline/adrs/ADR-DD-44070-libra-section-mapping.md`.

## Change

1. **New `LibraSectionCodes`** (`pcfdlrm-domain-aggregate`, package `uk.gov.moj.cpp.pcfdlrm.aggregate`): an
   immutable `Map<String, String>` from LIBRA `fileType` to section code, with
   `Optional<String> sectionCodeFor(String fileType)`. Rows: FR-2 of `01-requirements.md`.
2. **`MigratedCaseFileAggregate.sectionFor`** (~line 680), LIBRA branch only:
   1. section code = `LibraSectionCodes.sectionCodeFor(fileType)`, else `PSJH`;
   2. take the first document-type-access row with that section code (same rule as
      `MigratedCaseFileHandler.findDocumentTypeAccessReferenceData`) and return `(sectionCode, section)`;
   3. no row for that code → the PSJH row; no PSJH row → throw the existing `NotYetImplementedException`.
3. **XHIBIT branch:** unchanged, still `sections.get(fileType)` from parent bundle, throws on a miss.
4. **Handler:** unchanged. `getSections` still runs once per case because XHIBIT needs it.

Nothing downstream changes: `addMaterial`, `CCDocumentTypeValidationRule`, `MaterialEventProcessor` and the
court-document path already work from `(sectionCode, section)`.

## Why each LIBRA result for 0-22 and 99 is unchanged

| fileType | Before (parent bundle) | After (table) |
|---|---|---|
| 1, 2, 3, 6, 8, 9 | their target section | same section code in the table |
| 99 | PSJH | PSJH |
| 0, 4, 5, 7, 10-22 | no target → PSJH fallback | PSJH |
| anything else | PSJH fallback | PSJH fallback |

A code whose section has no document-type-access row went to PSJH before (left out of `getSections`), and still
does (step 2.3).

## Tests

- **Unit, `MigratedCaseFileAggregateTest`:**
  - LIBRA `1006`-`1010` → CS, KWS, WS, KE, TAI with their `documentTypeId` and Case level (parameterised).
  - LIBRA `1, 2, 3, 6, 8, 9` resolve to IDPC, MCEB, WS, UM, WS, EX with an **empty** `sections` map, proving parent
    bundle is not used for LIBRA (parameterised).
  - LIBRA table code whose section is missing from document type access → PSJH.
  - Existing DD-34174 and XHIBIT tests stay green unchanged.
- **IT, `ReceiveMigratedCaseFileIT.shouldSendEveryAcceptedLibraBundleForCourtDocumentOnAccept`:** add
  `1006`-`1010` to `LIBRA_BUNDLE_LEVELS` and `LIBRA_BUNDLE_DOCUMENT_TYPE_IDS` (switch both to `Map.ofEntries`;
  `Map.of` caps at 10). The test already sends one material per key and asserts level and `documentTypeId`
  through to Progression.
- **IT stub `referencedata.get-all-document-type-access.json`:** add CS, KWS, KE, TAI rows with the reference-data
  seed ids (WS already there):

  | sectionCode | section | id |
  |---|---|---|
  | CS | Case Summary | `460f8154-c002-11e8-a355-529269fb1459` |
  | KWS | Key witness Statements | `460f851e-c002-11e8-a355-529269fb1459` |
  | KE | Key Exhibits | `460f8c80-c002-11e8-a355-529269fb1459` |
  | TAI | Transcripts ABE interviews | `460f937e-c002-11e8-a355-529269fb1459` |

## Risks

- **A new section missing in an environment's reference data** files the material under PSJH silently, same as
  today for any unmapped code. All five are in the reference-data seed.
- **Two places to change for a new LIBRA code:** the table here, and reference data if the section is new. Accepted
  by the TA decision.
