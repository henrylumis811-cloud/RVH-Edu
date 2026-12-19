# RVH Edu — Class Performance Trend

## Change
- Added a chronological class-wide performance trend to class analytics.
- Each period average is calculated from complete learner results only.
- Each learner contributes at most once per period.
- Periods with no complete results are omitted.
- The trend uses the same selected-class learner scope and finalized, cutoff-limited history supplied by `AcademicDataService.classAnalytics`.
- Added regression tests for chronological ordering, complete-result filtering, learner counts, and exclusion of learners outside the selected class.

## Validation
- Source archive integrity checked after packaging.
- Android compilation and unit-test execution were not run because this source tree has no Gradle wrapper executable/JAR and no system Gradle installation was available.
