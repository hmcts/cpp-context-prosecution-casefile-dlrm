# 00 — Input Brief

> **Self-contained**: everything an SDLC stage needs for this story is in this directory.

| | |
|---|---|
| Epic | [DD-33029](https://hmcts.atlassian.net/browse/DD-33029): Receive case material for migrated case |
| Story | [DD-44070](https://hmcts.atlassian.net/browse/DD-44070): (Case level) Expose through the DLRM channel migration process these Case Material sections (Story 1). Ready for Dev |
| Related | DD-44071 (Story 2): same change for five more sections, delivered in the same PR. DD-34174: unmapped LIBRA material goes to PSJH (delivered). DD-43463: LIBRA case material happy path (delivered) |
| Repo | `cpp-context-prosecution-casefile-dlrm` (`pcfdlrm`). Base branch `team/libra4` |

## Epic framing

DD-33029 migrates the material a LIBRA case held in Court Store into CP with the case. pcfdlrm maps each
material's `fileType` (bundle code) to a CP case-material section, uploads it to Material, and once
Progression has created the case sends it to Progression as a court document. `fileType` is only the lookup
key: Progression receives the section's `documentTypeId` and name, never the code.

## Request (as given)

**As a** DLRM system user **I want** to migrate case materials to the correct sections on CP **so that** I can
find them when the case is opened.

Each scenario: GIVEN a LIBRA case with that kind of material, WHEN migrated, validated and matched with no other
errors, THEN the material is in Case materials under the named section for authorised users.

| Scenario | Section | In scope |
|---|---|---|
| 1 | Indictment | No (struck out) |
| 2 | Case Summary | Yes |
| 3 | Key witness Statements | Yes |
| 4 | Witness Statements | Yes |
| 5 | Key Exhibits | Yes |
| 6 | Exhibits | No (struck out) |
| 7 | Transcripts ABE interviews | Yes |

## Decisions given

- **Codes** (user, 2026-12-21): `1006` Case Summary, `1007` Key witness Statements, `1008` Witness Statements,
  `1009` Key Exhibits, `1010` Transcripts ABE interviews. DD-44071 uses `1001-1005`.
- **Mapping source** (TA): codes from `1001` onward are mapped inside pcfdlrm, not added to reference-data parent
  bundle. For LIBRA, one pcfdlrm table holds the whole mapping, including today's parent-bundle codes, so LIBRA
  is not half reference data, half local. XHIBIT keeps using parent bundle.

## Current behaviour (`team/libra4`)

1. `MigratedCaseFileHandler.getSections` builds `cpsBundleCode → (sectionCode, section)` from reference-data
   parent bundle + document type access, once per case.
2. `MigratedCaseFileAggregate.sectionFor` looks up `fileType` in that map. A LIBRA miss goes to PSJH (DD-34174);
   an XHIBIT miss throws.
3. `CCDocumentTypeValidationRule` matches the section name in document type access and sets `documentTypeId` and
   category on `MaterialAdded`.
4. Parent-bundle codes with a section today: `1 IDPC`, `2 MCEB`, `3 WS`, `6 UM`, `8 WS`, `9 EX`, `99 PSJH`.
   `0, 4, 5, 7, 10-22` have no target section, so they go to PSJH.

## Reference data (sections in scope)

| Code | sectionCode | section | category |
|---|---|---|---|
| 1006 | CS | Case Summary | Case level |
| 1007 | KWS | Key witness Statements | Case level |
| 1008 | WS | Witness Statements | Case level |
| 1009 | KE | Key Exhibits | Case level |
| 1010 | TAI | Transcripts ABE interviews | Case level |

Source: reference-data seed `SCRD_702_Document_Type_Access.csv` (`cpp-context-reference-data` `origin/main`).
The IT stub `referencedata.get-all-document-type-access.json` has only WS of these five today.
