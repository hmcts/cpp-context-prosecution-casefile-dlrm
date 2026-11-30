# 00 — Input Brief

> **Self-contained**: everything an SDLC stage needs for this story is in this directory.

| | |
|---|---|
| Epic | [DD-33029](https://tools.hmcts.net/jira/browse/DD-33029): Receive case material for migrated case |
| Story | [DD-34173](https://tools.hmcts.net/jira/browse/DD-34173): IDPC bundle to be stored as a bundle in IDPC section (no unbundling). 13 points, DLRM Sprint 69 |
| Related | DD-43463, LIBRA case material happy path (delivered). DD-33262, migrated material follows document matching (delivered). DD-43983, unhappy path |
| Repo | `cpp-context-prosecution-casefile-dlrm` (`pcfdlrm`). Base branch `team/libra4` |

## Epic framing

DD-33029 migrates the material a LIBRA case held in Court Store into CP with the case. A LIBRA submission
(`case.json` + `manifest.json` + files) goes through the stagingdlrm Function App and stagingdlrm to
pcfdlrm. pcfdlrm validates each material against reference data and uploads it to Material. Once
Progression has created the case, pcfdlrm sends each material to Progression as a court document. LIBRA
bundle codes 1, 2, 3, 6, 8 and 99 are accepted. Bundle **1 is the IDPC**.

## Request (as given)

**AC 1: Do not unbundle for the migrated cases.**
- GIVEN a case is being migrated from LIBRA to CP, AND the case has IDPC stored prior to migration
- WHEN the case is migrated to CP, AND this IDPC has been fetched
- THEN the material is migrated to CP along with the case

Once on CP, this IDPC must not be unbundled as per the usual IDPC unbundling flow for other material
migration, *i.e. it is stored in the IDPC bundle section*.

**AC 2: IDPC is received post-migration.**
- GIVEN a case has been successfully migrated from LIBRA to CP
- WHEN an IDPC bundle is received for the case
- THEN the IDPC bundle must behave as if the case were native to CP, and the IDPC should unbundle

**Ticket comments:**
- Simon Bartlett (2024-12-02): any document received post-migration behaves as if the case were a native
  CP case, so an IDPC unbundles.
- vijay dabas (2026-11-25): "We are not dealing with eject case here."

## How unbundling works on the live route

Traced across the following repos and branches:

| Repo | Branch |
|---|---|
| prosecutioncasefile | `team/libra1` |
| staging-prosecutors | `main` |
| material | `team/25.104.x` |
| progression | `team/libra4` |
| defence | `team/libra4` |

1. **Prosecutioncasefile decides.** `MaterialEventProcessor.handleMaterialAdded` uploads the **whole bundle** to
   Material, then calls `initiateMaterialForUnbundling`
   (`prosecutioncasefile-event-processor/.../MaterialEventProcessor.java:110-130, :164-184`). That publishes
   `public.prosecutioncasefile.document-bundle-arrived-for-unbundling` **only if both** of these hold:
   - the `MaterialAdded` carries a `cmsDocumentIdentifier` (CPS/CMS route only);
   - reference data `parent-bundle-section.unbundleFlag` is true for its `materialType` (cpsBundleCode)
     (`ReferenceDataService.isDocumentNeedsUnBundling`, `:20-45`).
2. **Staging-prosecutors splits.**
   - `DocumentUnbundleEventProcessor.handleDocumentUnbundling` (`:117-159`) splits the PDF by the reference-data
     `bundleSections` (`FileSplitter.java:32-38`).
   - Each child is marked `isUnbundledDocument = true` (`UnbundleSubmission.java:101`).
   - Each child is sent back to prosecutioncasefile as `add-material(s)` and filed under its own section.
3. **`isUnbundledDocument` marks a child of a split, never a bundle.** Material only stores it and passes it
   on. Progression uses it only to suppress defence emails for child documents
   (`CourtDocumentAddedProcessor.java:256-268`). Neither context splits anything.
4. **Progression does not unbundle on document type.** For the IDPC document type
   (`41be14e8-9df5-4b08-80b0-1e670bc80a5b`) it only publishes `public.progression.idpc-document-received`
   (`CourtDocumentAddedProcessor.java:62, :209-222`). Defence consumes that to record IDPC details for the
   defendant (`DefenceClientEventProcessor.java:49-61`).
5. The **whole bundle** is filed under the parent bundle's section (IDPC). When the section code is `IDPC`,
   prosecutioncasefile also publishes `public.prosecutioncasefile.defendant-idpc-added`
   (`MaterialEventProcessor.java:526-527`).

## Current behaviour in pcfdlrm (`team/libra4`)

- Bundle code → section mapping (`MigratedCaseFileHandler.getSections`, `:120-146`): LIBRA bundle `1` →
  parent bundle `IDPC` → `targetSectionCode IDPC` → document-type-access `IDPC bundle`
  (sectionCode `IDPC`, Defendant level).
- `MaterialAdded` carries that `sectionCode`. `MaterialEventProcessor.uploadToMaterialContext` sends it in
  ccMetadata to `material.command.upload-file`.
- `isUnbundledDocument` is never set by pcfdlrm. The aggregate and handler never populate it, so the processor
  never adds it (`MaterialEventProcessor.java:135-137`).
- pcfdlrm has no `cmsDocumentIdentifier`, never reads `unbundleFlag`, and publishes no
  `document-bundle-arrived-for-unbundling`. **A migrated IDPC therefore cannot be unbundled.** It reaches
  Progression as one defendant-level court document of the IDPC bundle document type (DD-43463, DD-33262).
- No test asserts any of this for bundle 1 specifically.

## Post-migration material (AC 2)

- AC 2 is about material arriving **after** migration on a live route (CPS through staging-prosecutors and
  prosecutioncasefile). pcfdlrm is not on that path, so nothing in this repo can stop it unbundling.
- Related observation (not traced to the end):
  - staging-prosecutors resolves the case by URN through the system ID mapper (`SystemIdMapperService.getCppCaseIdFor`).
  - stagingdlrm registers an `OU_URN → CASE_FILE_ID` mapping for migrated cases (`SystemMapperService.java:26-27, :102`).
  - The prosecutioncasefile `ProsecutionCaseFile` aggregate for a migrated case holds no received case, because
    pcfdlrm creates the case in Progression directly.
  - So whether post-migration CPS material is accepted at all, or held as pending, is a general
    post-migration-material question, not an IDPC one.
