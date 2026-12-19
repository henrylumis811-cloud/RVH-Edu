# XLSX cell text length validation

- Added a pre-write guard for Excel's 32,767-character per-cell text limit.
- Oversized text now stops the Excel export with a clear CSV alternative and row/column location instead of producing a workbook Excel may reject.
- Numeric cells are not treated as text and remain unaffected.
- Added focused boundary, over-limit, location-message, and numeric-value tests.
- No grading, learner data, CSV, or PDF behavior changed.
