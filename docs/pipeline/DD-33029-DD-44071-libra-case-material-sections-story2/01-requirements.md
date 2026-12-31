# 01 — Requirements

- **Story:** DD-44071. See `00-input-brief.md`.
- **Scope:** pcfdlrm only, LIBRA only. XHIBIT is unchanged.

## Requirements

| ID | Requirement |
|----|-------------|
| FR-1 | The LIBRA mapping table gains `1001 SFR`, `1002 CM`, `1003 WI`, `1004 TD`, `1005 END`. |
| FR-2 | Section name, `documentTypeId` and category come from reference-data document type access, as for every other code. |
| FR-3 | No other LIBRA code and no XHIBIT behaviour changes. |

## Acceptance criteria

- **AC-1:** GIVEN a LIBRA case with a material of `fileType` `1001`/`1002`/`1003`/`1004`/`1005`, WHEN migrated
  and accepted, THEN it is uploaded and sent to Progression under Streamlined Forensic reports / Case
  Management / Witness Information / Trial Documents / Electronic Notifications, Case level.
- **AC-2:** At least one IT covers the new codes; all existing unit tests and ITs pass.

## Open questions

None.
