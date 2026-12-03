# RVH Edu – Class Results PDF Export Safety

## Change

Hardened the class-results register PDF export in `AcademicExportManager`.

- Render the PDF into a temporary file in the same export directory.
- Keep any existing completed class-results PDF until the replacement is fully rendered and non-empty.
- Replace the final file only after successful rendering; restore the previous file if finalization fails.
- Delete abandoned temporary files in the cleanup path.
- Close `PdfDocument` in `finally`, including when page rendering or writing fails.
- Serialize class-results PDF writes to avoid concurrent exports racing over the same cache filename.

## Scope

Only the class-results PDF export path changed. CSV and Excel exports, grading, ranking, analytics, database storage, and report-card/certificate content were not changed.

## Validation

- Source inspected against the preceding PDF lifecycle and atomic-write work.
- ZIP archive integrity checked after packaging.
- Full Android build and device testing not performed.
