# 03 — Stories

One story, one repo (`cpp-context-prosecution-casefile-dlrm`), branched from `team/libra4`.

## DD-34173: A migrated LIBRA IDPC is stored as a bundle in the IDPC section

**As an** authorised HMCTS user
**I want** an IDPC migrated from LIBRA to stay as one bundle in the IDPC section
**so that** the case shows the IDPC as it was held before migration.

### Acceptance criteria

- **AC-1: not unbundled.** GIVEN a LIBRA case with an IDPC (bundle 1), WHEN it is migrated, THEN pcfdlrm
  raises exactly one material for it, with section `IDPC`, the `IDPC bundle` document type, Defendant level,
  and no `isUnbundledDocument`.
- **AC-2: stored whole.** GIVEN that IDPC, THEN it is uploaded to Material exactly once, with ccMetadata
  `sectionCode: IDPC` and no `isUnbundledDocument`.
- **AC-3: reaches the case whole.** GIVEN the case is accepted, THEN Progression receives exactly one
  `add-court-document` for the IDPC, with one material, the IDPC bundle document type, the migrated
  defendant, and no `isUnbundledDocument`.
- **AC-4: no unbundling trigger.** GIVEN pcfdlrm handles a migrated material, THEN it sends only the Material
  upload command and publishes no unbundling event.
- **AC-5: post-migration IDPC unchanged.** An IDPC received after migration follows the live
  prosecutioncasefile and staging-prosecutors route. pcfdlrm is not involved, and nothing changes.
- **AC-6: no regression.** All existing unit tests and ITs pass, including XHIBIT and the other LIBRA bundles.

### Tasks

| # | Task | Design ref | AC |
|---|------|-----------|----|
| T1 | `MaterialEventProcessorTest`: in the section-code test, use `IDPC`; assert ccMetadata `sectionCode`, no `isUnbundledDocument`, and `verifyNoMoreInteractions(sender)` | C2 | AC-2, AC-4 |
| T2 | IT helper `uploadFileRequestsFor(fileCloudLocation, expected)` on `ReceiveMigratedCaseFileHelper` | C1 | — |
| T3 | New IT `shouldStoreLibraIdpcBundleWholeInIdpcSectionOnAccept` (bundle 1, location 32): `MaterialAdded`, upload and Progression assertions | C1 | AC-1–3 |
| T4 | Run unit tests, then `ReceiveMigratedCaseFileIT`, then the full IT suite (`./runIntegrationTests.sh`) | — | AC-6 |
| T5 | Only if T1/T3 expose a defect: failing unit test, minimal fix, and a "Defect found" note in `02-design.md` | FR-5 | — |

### Definition of done

- T1–T4 complete and green locally.
- One squashed commit and a PR against `team/libra4`, with a short description.
- No production code changed unless T5 was triggered.
- G2 (post-migration material reaching prosecutioncasefile) and G3 (IDPC document type in production
  reference data) raised with the TA/TL. They do not block this story.

### Out of scope

- Eject (ticket comment).
- Changing the live unbundling route.
- Post-migration material acceptance in prosecutioncasefile (G2): a separate story if confirmed.
- XHIBIT.
