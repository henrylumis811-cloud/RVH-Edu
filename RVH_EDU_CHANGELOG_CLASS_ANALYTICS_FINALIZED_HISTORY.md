# Class analytics: finalized, class-scoped history

- Class risk/progress history now excludes assessment records that are still drafts; only finalized assessment IDs can influence learner progress and risk flags.
- Historical comparisons are limited to enrollment history for the selected class, so a learner's results from a different class cannot affect the current class's progress indicators.
- The selected year/term/section cutoff remains in place, preventing later assessment periods from influencing earlier views.
- Added a regression test proving an unfinalized later assessment is excluded from learner progress.
