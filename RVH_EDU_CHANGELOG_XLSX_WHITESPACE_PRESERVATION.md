# RVH Edu – Excel cell whitespace preservation

- Excel inline-string cells now declare `xml:space="preserve"` when their text begins or ends with whitespace.
- This protects intentionally padded learner names and configured labels from being silently trimmed by spreadsheet readers.
- Added focused unit coverage for boundary whitespace detection.
- Numeric cells and text without boundary whitespace retain their existing output format.
- No grading, ranking, assessment, CSV, or PDF behavior changed.
