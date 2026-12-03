# RVH Edu — Atomic PDF export

- Report cards and certificates are now written to a temporary file before replacing the final cached PDF.
- A previously completed export is preserved until its replacement has been written successfully.
- Failed or interrupted writes do not leave a truncated PDF at the final export path; temporary files are cleaned up and the previous file is restored when possible.
- No document content, grading, ranking, assessment, or database behavior changed.
- Android build and device testing remain pending.
