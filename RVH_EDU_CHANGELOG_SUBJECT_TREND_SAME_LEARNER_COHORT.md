# Subject trend same-learner cohort comparison

- Subject trend direction and first-to-latest change now use only learners with valid subject marks in every included assessment period.
- Periods where a subject has no valid marks are retained as empty cohort periods; they cannot be silently skipped to create a misleading comparison.
- The analytics signal exposes the comparable learner count and whether a shared cohort exists.
- The class analytics screen explains the shared-cohort count or warns when no common cohort exists.
- Added regression tests showing that changing roster composition cannot reverse a same-learner trend, and that disjoint cohorts produce insufficient history.
- Period-level subject averages remain available as descriptive class aggregates; the direction signal is separately cohort-adjusted.
