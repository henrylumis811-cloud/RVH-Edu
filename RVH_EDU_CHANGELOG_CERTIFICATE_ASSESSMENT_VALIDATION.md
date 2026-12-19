# Certificate assessment identity validation

- Certificate creation now receives the actual `AcademicAssessment`, rather than separately supplied optional term/section labels.
- The builder rejects a result whose learner ID or assessment ID does not match the certificate inputs.
- The certificate stores the assessment ID and its term/section identity from that same assessment object.
- Export naming and the printed assessment label now use the required assessment identity; callers can no longer create a certificate with missing or mismatched term/section labels.
- Eligibility remains conservative: incomplete results cannot receive a certificate.
- No grading, ranking, database, or mark calculation logic changed.
