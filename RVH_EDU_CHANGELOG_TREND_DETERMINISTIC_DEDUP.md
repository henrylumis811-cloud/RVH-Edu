# RVH Edu change: deterministic class trend deduplication

- Class-level and subject-level trend aggregation now sorts same-period learner snapshots by learner ID and assessment label before deduplicating each learner.
- This removes dependence on incoming collection order when duplicate snapshots exist for one learner in a period.
- No aggregation policy or displayed metric was otherwise changed.
- Android build and tests were not run in this environment.
