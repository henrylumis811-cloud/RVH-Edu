# RVH Edu change: subject performance trends

## Change
- Added class-scoped subject performance trend data for each historical assessment period.
- Trends aggregate each subject's normalized percentage across learners in the selected class.
- Only complete, finalized historical snapshots already admitted to learner progress are included.
- Missing subject marks are excluded from the subject average, not treated as zero.
- Subject trend entries are ordered by subject and then academic year, term, and section.
- Added per-subject historical trend rows to the Class Analytics screen.

## Regression coverage
- Verifies subject averages across periods and excludes incomplete snapshots.
- Verifies learners outside the selected class cannot affect subject trends.

## Validation
- ZIP integrity and root project layout checked.
- Android compilation and unit tests not run: no Gradle wrapper/executable is available in this environment.
