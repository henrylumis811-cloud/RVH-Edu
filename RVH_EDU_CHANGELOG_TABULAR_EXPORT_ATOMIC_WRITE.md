# RVH Edu — Atomic CSV and Excel Export Writes

## Change
- CSV and XLSX class-results exports now write to a temporary file before replacing the final export.
- The previous complete export is preserved until the replacement is fully written and non-empty.
- Failed finalization attempts restore the previous export, and temporary files are cleaned up.
- PDF export behavior is unchanged.

## Scope
- Export reliability only. No changes to grading, ranking, assessment selection, school data, or database structures.
