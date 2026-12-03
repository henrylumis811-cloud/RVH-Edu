# RVH Edu change: subject trend missing-period gap

- Subject trend direction now retains every finalized, complete assessment period between the first and latest period in which that subject has valid marks.
- A period with no valid marks for the subject interrupts same-learner cohort comparability instead of being skipped, preventing a trend from bridging a missing assessment period.
- Periods before the subject first appears or after its latest recorded period do not unnecessarily invalidate its trend.
- Added a regression test proving that Term 1 and Term 3 marks cannot be treated as consecutive when Term 2 has no subject marks.
- Existing descriptive subject averages remain unchanged; this only makes the direction signal more conservative and accurate.

Android compilation and unit-test execution were not performed in this environment because Gradle is unavailable.
