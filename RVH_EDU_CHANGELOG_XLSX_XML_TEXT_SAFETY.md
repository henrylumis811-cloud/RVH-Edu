# XLSX XML text safety

- Hardened spreadsheet text encoding for learner names, school names, configured subject labels, and status text.
- XML 1.0-forbidden control characters and unpaired surrogates are removed before values are written into worksheet XML.
- XML markup characters remain escaped; valid tabs, line feeds, carriage returns, and supplementary Unicode characters are preserved.
- Added focused unit tests for escaping, invalid controls, valid whitespace/emoji, and malformed surrogate input.
- No changes to marks, grading, ranking, assessment identity, or export filenames.
