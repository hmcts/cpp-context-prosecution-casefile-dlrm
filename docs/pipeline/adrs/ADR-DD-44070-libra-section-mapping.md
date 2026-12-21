# ADR — LIBRA material section mapping owned by pcfdlrm

- **Status:** Accepted (2026-12-21, TA decision)
- **Stories:** [DD-44070](https://hmcts.atlassian.net/browse/DD-44070), [DD-44071](https://hmcts.atlassian.net/browse/DD-44071) / epic [DD-33029](https://hmcts.atlassian.net/browse/DD-33029)
- **Repo:** `cpp-context-prosecution-casefile-dlrm` only.

## Context

A migrated material's `fileType` (bundle code) picks its CP case-material section. Today pcfdlrm resolves it
through reference-data parent bundle (`cpsBundleCode → targetSectionCode`), then document type access for the
section's name, id and category. LIBRA now sends new codes from `1001` onward for sections parent bundle does not
map.

## Decision

1. Codes from `1001` onward are mapped in pcfdlrm, not added to reference-data parent bundle.
2. For LIBRA, one pcfdlrm table (`LibraSectionCodes`) holds the whole mapping: today's parent-bundle codes, `99`,
   and the new codes. Parent bundle is not used for LIBRA, so the LIBRA mapping is in one place.
3. The table holds section codes only. Section name, `documentTypeId`, category and access stay in reference-data
   document type access.
4. A LIBRA code not in the table, or whose section is missing from reference data, goes to PSJH (DD-34174).
5. XHIBIT is unchanged: still parent bundle.

## Consequences

- Adding a LIBRA code is a pcfdlrm change and release, not a reference-data load.
- LIBRA no longer follows parent-bundle edits. A change to a parent-bundle row for codes `0-22` or `99` must be
  repeated in the table if LIBRA should follow it.
- A new section still needs its document-type-access row in reference data first.
