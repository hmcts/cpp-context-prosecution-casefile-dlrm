# 01 — Requirements

- **Story:** DD-34173. See `00-input-brief.md`.
- **Scope:** pcfdlrm only, LIBRA only. Eject is out of scope (ticket comment). XHIBIT is unchanged.

## Finding

AC 1 is met by construction today. pcfdlrm never takes the only route that unbundles: a prosecutioncasefile
`MaterialAdded` with a `cmsDocumentIdentifier` whose reference-data `unbundleFlag` is true. pcfdlrm files a
migrated LIBRA IDPC (bundle 1) whole, under the IDPC section. AC 2 happens on the live CPS route, which pcfdlrm
does not touch. Nothing pins any of this with a test, so a later change could silently start unbundling a
migrated IDPC. An example would be copying prosecutioncasefile's `initiateMaterialForUnbundling` into pcfdlrm.

**Proposed scope:** prove AC 1 with tests and record AC 2 as owned by the live route. No production change
unless a test exposes a defect.

## Gaps

| # | Gap | Evidence |
|---|-----|----------|
| G1 | No test pins that a migrated IDPC is filed whole under the IDPC section | `MigratedCaseFileAggregateTest`, `MaterialEventProcessorTest`, `ReceiveMigratedCaseFileIT` have no bundle-1 / `isUnbundledDocument` assertion for LIBRA |
| G2 | AC 2 cannot be proven from pcfdlrm. Separately, it is unconfirmed whether post-migration CPS material for a migrated case is accepted by prosecutioncasefile at all, since that aggregate holds no received case | `00-input-brief.md`, Post-migration material |
| G3 | The migrated IDPC raises defence's IDPC record only if reference data gives the "IDPC bundle" section the IDPC document type `41be14e8-…`. The IT stubs use a different id. pcfdlrm publishes no `defendant-idpc-added` (prosecutioncasefile's own event, consumed by prosecutioncasefile only) | `CourtDocumentAddedProcessor.java:62`; `DefenceClientEventProcessor.java:49` |

## Requirements

| ID | Requirement |
|----|-------------|
| FR-1 | A LIBRA material with bundle code `1` results in exactly one `MaterialAdded`, with section code `IDPC`, the `IDPC bundle` document type from reference data, Defendant level, and no `isUnbundledDocument`. |
| FR-2 | Its `material.command.upload-file` carries `sectionCode: IDPC` in ccMetadata and no `isUnbundledDocument`. |
| FR-3 | On accept, Progression receives exactly one `add-court-document` for it (the whole bundle), with no `isUnbundledDocument`. |
| FR-4 | pcfdlrm publishes no unbundling trigger for migrated material. No `document-bundle-arrived-for-unbundling` or equivalent exists in its publications. |
| FR-5 | No production change unless FR-1–FR-4 expose a defect. |
| FR-6 | G2 and G3 are recorded, not changed. |

## Acceptance criteria

- **AC-1:** GIVEN a LIBRA case with an IDPC (bundle 1), WHEN it is migrated and accepted, THEN the IDPC is
  uploaded once and sent to Progression once, as a whole bundle in the IDPC section, and is not marked as an
  unbundled document.
- **AC-2:** GIVEN a migrated case, WHEN an IDPC arrives later on a live route, THEN pcfdlrm takes no part.
  Unbundling follows the live prosecutioncasefile and staging-prosecutors flow (no change, documented).
- **AC-3:** GIVEN any XHIBIT or other LIBRA bundle, THEN behaviour is as today.

## Open questions (for TA/TL)

1. **G2: post-migration material.** Does CPS material sent after migration reach a migrated case in
   prosecutioncasefile, or does it sit as pending and expire? If it is a gap, it affects all post-migration
   material, so it needs its own story, not this one.
2. **G3: IDPC document type.** In production reference data, does the `IDPC bundle` section map to document
   type `41be14e8-9df5-4b08-80b0-1e670bc80a5b`? If yes, defence records the migrated IDPC as it would a native
   one. If not, should it?
