# Class Analytics — Assessed Pass Rate

- Corrected the class-level pass-rate denominator to include every learner with at least one recorded mark in the selected finalized assessment.
- Learners with no recorded marks are excluded from the pass-rate denominator; partial assessments are not automatically counted as failures.
- Kept the class average, highest, and lowest figures restricted to complete results so those established summary measures do not silently change meaning.
- Updated the snapshot to label the metric `Pass rate · assessed` and show the assessed learner count.
- Added regression tests for partial assessment inclusion and the no-assessed-learners case.
- Existing subject-level assessed pass rates, school-configured thresholds, and finalized-assessment scoping are unchanged.
