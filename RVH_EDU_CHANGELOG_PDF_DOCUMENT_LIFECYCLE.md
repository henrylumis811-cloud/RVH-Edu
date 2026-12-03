# PDF document lifecycle safety

- Report-card and certificate PDF documents are now closed in `finally` blocks.
- If page rendering or writing to the temporary export file fails, Android's `PdfDocument` is still released.
- The existing temporary-file export and previous-file preservation flow remains unchanged.
- No grading, ranking, assessment, database, or PDF layout behavior changed.
