# 00 — Input Brief

> **Self-contained**: everything an SDLC stage needs for this story is in this directory.

| | |
|---|---|
| Epic | [DD-33029](https://hmcts.atlassian.net/browse/DD-33029): Receive case material for migrated case |
| Story | [DD-44071](https://hmcts.atlassian.net/browse/DD-44071): (Case level) Expose through the DLRM channel migration process these Case Material sections (Story 2). Ready for Dev |
| Related | DD-44070 (Story 1): introduces the LIBRA mapping table, same PR. DD-34174: unmapped LIBRA material goes to PSJH (delivered) |
| Repo | `cpp-context-prosecution-casefile-dlrm` (`pcfdlrm`). Base branch `team/libra4` |

## Epic framing

DD-33029 migrates the material a LIBRA case held in Court Store into CP with the case. pcfdlrm maps each
material's `fileType` (bundle code) to a CP case-material section, uploads it to Material, and once
Progression has created the case sends it to Progression as a court document. `fileType` is only the lookup
key: Progression receives the section's `documentTypeId` and name, never the code.

TA decision: codes from `1001` onward are mapped inside pcfdlrm. For LIBRA, one pcfdlrm table holds the whole
mapping (today's parent-bundle codes plus the new ones); XHIBIT keeps using reference-data parent bundle.
DD-44070 introduces that table; this story adds five rows to it.

## Request (as given)

**As a** DLRM system user **I want** to migrate case materials to the correct sections on CP **so that** I can
find them when the case is opened.

| Scenario | Section | In scope |
|---|---|---|
| 1 | Streamlined Forensic reports | Yes |
| 2 | Case Management | Yes |
| 3 | Witness Information | Yes |
| 4 | Trial Documents | Yes |
| 5 | Jury material | No (struck out) |
| 6 | Private section - Jury notes | No (struck out) |
| 7 | Electronic Notifications | Yes |

## Decisions given

- **Codes** (user, 2026-12-21): `1001` to `1005` in scenario order, no gaps.

## Reference data (sections in scope)

| Code | sectionCode | section | category | source |
|---|---|---|---|---|
| 1001 | SFR | Streamlined Forensic reports | Case level | seed `SCRD_702_Document_Type_Access.csv` |
| 1002 | CM | Case Management | Case level | seed |
| 1003 | WI | Witness Information | Case level | seed |
| 1004 | TD | Trial Documents | Case level | seed |
| 1005 | END | Electronic Notifications | Case level | live `document_type_access` (not in seed), id `f471eb51-614c-4447-bd8d-28f9c2815c9e` |

None of these five are in the IT stub `referencedata.get-all-document-type-access.json` today.
