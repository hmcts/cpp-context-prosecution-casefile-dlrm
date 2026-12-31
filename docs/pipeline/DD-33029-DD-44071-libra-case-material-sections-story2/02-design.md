# 02 — Design

- **Story:** DD-44071. See `01-requirements.md`.
- **ADR:** `docs/pipeline/adrs/ADR-DD-44070-libra-section-mapping.md` (the LIBRA mapping table decision).

## Change

The LIBRA mapping table `LibraSectionCodes` (`pcfdlrm-domain-aggregate`, introduced by DD-44070 in the same PR)
gains five rows: `1001 SFR`, `1002 CM`, `1003 WI`, `1004 TD`, `1005 END`. For LIBRA, `sectionFor` looks up
`fileType` in that table, then takes the first document-type-access row with that section code; a miss goes to
parent bundle, then PSJH. No other code changes.

## Tests

- **Unit, `MigratedCaseFileAggregateTest`:** LIBRA `1001`-`1005` → SFR, CM, WI, TD, END with their
  `documentTypeId` and Case level (same parameterised test as DD-44070).
- **IT, `ReceiveMigratedCaseFileIT.shouldSendEveryAcceptedLibraBundleForCourtDocumentOnAccept`:** add
  `1001`-`1005` to `LIBRA_BUNDLE_LEVELS` and `LIBRA_BUNDLE_DOCUMENT_TYPE_IDS`.
- **IT stub `referencedata.get-all-document-type-access.json`:** add five rows:

  | sectionCode | section | id | source |
  |---|---|---|---|
  | SFR | Streamlined Forensic reports | `460f95d6-c002-11e8-a355-529269fb1459` | seed |
  | CM | Case Management | `6b9df1fb-7bce-4e33-88dd-db91f75adeb8` | seed |
  | WI | Witness Information | `460faa26-c002-11e8-a355-529269fb1459` | seed |
  | TD | Trial Documents | `460fa0da-c002-11e8-a355-529269fb1459` | seed |
  | END | Electronic Notifications | `f471eb51-614c-4447-bd8d-28f9c2815c9e` | live reference data |

## Risks

- **Electronic Notifications is not in the reference-data seed**, only in live reference data. An environment
  built from the seed alone has no END row, so `1005` material lands in PSJH there.
