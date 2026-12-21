# 01 — Requirements

- **Story:** DD-44070. See `00-input-brief.md`.
- **Scope:** pcfdlrm only, LIBRA only. XHIBIT is unchanged.

## Finding

LIBRA codes `1006-1010` are in no mapping today, so they fall back to PSJH. The story needs a LIBRA-only
mapping table in pcfdlrm that holds every LIBRA code, and `sectionFor` must use it for LIBRA.

## Requirements

| ID | Requirement |
|----|-------------|
| FR-1 | For a LIBRA case, `fileType` is resolved to a section code through one pcfdlrm-owned LIBRA table. Parent bundle is not used for LIBRA. |
| FR-2 | The table holds: `1 IDPC`, `2 MCEB`, `3 WS`, `6 UM`, `8 WS`, `9 EX`; `0, 4, 5, 7, 10-22, 99 PSJH`; `1006 CS`, `1007 KWS`, `1008 WS`, `1009 KE`, `1010 TAI`. |
| FR-3 | The table holds section codes only. Section name, `documentTypeId`, category and access come from reference-data document type access, as today. |
| FR-4 | A LIBRA `fileType` not in the table goes to PSJH, as today (DD-34174). |
| FR-5 | `fileType` stays as received on the material. Progression gets the section's `documentTypeId` and name, as today. |
| FR-6 | XHIBIT is unchanged: still resolved through parent bundle, and still throws on a miss. |
| FR-7 | Existing LIBRA results for `0-22` and `99` are unchanged. |

## Acceptance criteria

- **AC-1:** GIVEN a LIBRA case with a material of `fileType` `1006`/`1007`/`1008`/`1009`/`1010`, WHEN migrated
  and accepted, THEN it is uploaded and sent to Progression under Case Summary / Key witness Statements /
  Witness Statements / Key Exhibits / Transcripts ABE interviews, Case level.
- **AC-2:** GIVEN a LIBRA case with `fileType` `3` and `0`/`18`, THEN they still land in Witness Statements and
  PSJH (DD-34174 IT unchanged).
- **AC-3:** GIVEN an XHIBIT case, THEN behaviour is unchanged.
- **AC-4:** At least one IT covers the new codes; all existing unit tests and ITs pass.

## Open questions

None. Where the table lives (code vs config) is a Stage 2 design choice.
