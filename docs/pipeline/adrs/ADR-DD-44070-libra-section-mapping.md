# ADR — LIBRA material section mapping owned by pcfdlrm

- **Status:** Accepted (2026-12-21, TA decision; revised 2026-12-30, TA: table holds only codes from `1001`)
- **Stories:** [DD-44070](https://hmcts.atlassian.net/browse/DD-44070), [DD-44071](https://hmcts.atlassian.net/browse/DD-44071) / epic [DD-33029](https://hmcts.atlassian.net/browse/DD-33029)
- **Repo:** `cpp-context-prosecution-casefile-dlrm` only.

## Context

A migrated material's `fileType` (bundle code) picks its CP case-material section. Today pcfdlrm resolves it
through reference-data parent bundle (`cpsBundleCode → targetSectionCode`), then document type access for the
section's name, id and category. LIBRA now sends new codes from `1001` onward for sections parent bundle does not
map.

## Decision

1. Codes from `1001` onward are mapped in pcfdlrm, not added to reference-data parent bundle.
2. The pcfdlrm table (`LibraSectionCodes`) holds only those codes. LIBRA codes `0-22` and `99` keep using parent
   bundle, so each code is mapped in one place.
3. The table holds section codes only. Section name, `documentTypeId`, category and access stay in reference-data
   document type access.
4. A LIBRA code in neither the table nor parent bundle, or whose section is missing from reference data, goes to PSJH (DD-34174).
5. XHIBIT is unchanged: still parent bundle.

## Consequences

- Adding a LIBRA code from `1001` onward is a pcfdlrm change and release, not a reference-data load.
- LIBRA codes `0-22` and `99` follow parent-bundle edits, as before.
- If parent bundle ever holds the new codes, the table can be deleted.
- A new section still needs its document-type-access row in reference data first.
