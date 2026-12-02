# 02 — Design

- **Story:** DD-34173. Inputs: `00-input-brief.md`, `01-requirements.md`.
- **Shape:** test-only. No production code, schema, subscription or event changes. No ADR: the decision that a
  migrated IDPC is filed whole follows from pcfdlrm never taking the live unbundling route. It is recorded in
  `01-requirements.md`.

## Flow under test (unchanged)

```mermaid
sequenceDiagram
    participant IT as ReceiveMigratedCaseFileIT
    participant P as pcfdlrm
    participant M as material (WireMock + simulated reply)
    participant PR as progression (WireMock)

    IT->>P: receive-migrated-case-file (LIBRA, one material, bundle 1)
    P-->>IT: pcfdlrm.events.material-added (sectionCode IDPC, no isUnbundledDocument)
    P->>M: upload-file ×1 (whole bundle, ccMetadata.sectionCode IDPC, no isUnbundledDocument)
    Note over P: no unbundling trigger: pcfdlrm has no cmsDocumentIdentifier / unbundleFlag path
    IT->>P: material.material-added (echo)
    IT->>P: accept-migrated-case
    P->>PR: add-court-document ×1 (IDPC bundle type, Defendant level, no isUnbundledDocument)
```

## Changes

### C1 — IT: a migrated LIBRA IDPC is stored whole in the IDPC section

Add `shouldStoreLibraIdpcBundleWholeInIdpcSectionOnAccept` to `ReceiveMigratedCaseFileIT`. It follows the shape of
`shouldSendLibraMaterialUploadDateAsCourtDocumentReceivedDateTimeOnAccept`: an allocation-decision payload
switched to LIBRA, with a **single** material:
- bundle `1`, `fileName bundle-1.pdf`
- upload location `http://inazure/secrets/32` (unique across the run; 25–31 are taken)

Assertions:

1. **`MaterialAdded`** (FR-1):
   - `sectionCode` is `IDPC`;
   - `documentType` is `IDPC bundle`;
   - `documentTypeId` is `LIBRA_BUNDLE_DOCUMENT_TYPE_IDS.get("1")`;
   - `documentCategory` is `Defendant level`;
   - `material` has no `isUnbundledDocument`.
2. **Material upload** (FR-2): await exactly one `findAll(postRequestedFor(urlPathMatching(UPLOAD_FILE_URL)).withRequestBody(containing("http://inazure/secrets/32")))`.
   The body is a JSON envelope with ccMetadata under `_metadata.ccMetadata`. It contains no `isUnbundledDocument`,
   and `_metadata.ccMetadata.sectionCode` is `IDPC`.
3. **Progression** (FR-3): echo `material.material-added` with the `documentTypeId` and category from step 1,
   accept the case, then:
   - `addCourtDocumentRequestsByMaterialIdFor(caseId, 1)` returns exactly one request, keyed by the echoed
     material id;
   - its `courtDocument.documentTypeId` is the IDPC bundle type;
   - `documentCategory.defendantDocument.defendants` is `[defendantId]`;
   - `courtDocument.materials` has size 1;
   - neither the body nor `courtDocument` has `isUnbundledDocument`.

Add a small helper next to `addCourtDocumentRequestsByMaterialIdFor` on `ReceiveMigratedCaseFileHelper`, e.g.
`uploadFileRequestsFor(String fileCloudLocation, int expected) : List<JsonObject>`. Reuse
`AddMaterialHelper.UPLOAD_FILE_URL` and do not add a new literal.

### C2 — Processor unit test: IDPC goes to Material once, unflagged, with nothing else sent

`MaterialEventProcessorTest` fixtures use section code `"IPDC"` (`:325, :351, :377`), a typo. So no test
exercises the real `IDPC` code on upload. Extend `shouldUploadMaterialWhenMaterialAddedEventWithSectionCode`:
- build the event with `sectionCode "IDPC"` (fix the fixture used by this test only);
- assert ccMetadata `sectionCode` is `IDPC`; `verifyUploadMaterialWhenMaterialAddedEventForNonSJP` doesn't check it today;
- assert the upload payload has no `isUnbundledDocument` (already asserted for `false`);
- add `verifyNoMoreInteractions(sender)` after the single `send`. This pins that handling a material emits only
  the upload, and no unbundling trigger or other command (FR-4).

The other two `"IPDC"` fixtures are not touched. They aren't about section code, and changing them is unrelated churn.

### Not changed

- Production code, including `MaterialEventProcessor`, `MigratedCaseFileHandler.getSections` and the aggregate.
- `public-publications-descriptor.yaml` still publishes only `public.pcfdlrm.migrated-case-file-processed`.
  FR-4 is pinned by C2 at the processor and by this descriptor, which has no unbundling event to subscribe to.
- AC 2 (post-migration IDPC) is the live route, so nothing is added here.
- G2 (post-migration material reaching prosecutioncasefile) and G3 (IDPC document type in production reference
  data) are open questions in `01-requirements.md`.

## Defect handling (FR-5)

If C1 or C2 shows a migrated IDPC being flagged, split, or sent more than once:
1. Write a failing unit test at the lowest layer.
2. Make the minimal fix.
3. Add a "Defect found" note to this file before raising the PR.

## Risks

| Risk | Mitigation |
|---|---|
| Shared WireMock journal | Filter on the unique upload location and on the test's random `caseId` |
| The stub's `IDPC` section code maps to two document-type-access rows (`IDPC bundle`, `Applications`) | `getSections` picks the first match. Pin `IDPC bundle`/Defendant level in C1 so a stub or ordering change fails loudly |
