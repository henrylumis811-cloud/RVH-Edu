# Class analytics — risk threshold validation

## Change

Validated `AcademicAnalytics.Thresholds` at construction time so invalid risk settings cannot silently distort learner attention flags.

- Low-average and weak-subject thresholds must be finite percentages in the inclusive 0–100 range.
- Decline points must be finite and greater than zero.
- High-decline points must be finite and greater than or equal to the ordinary decline threshold.
- Valid boundary percentage values remain supported.

## Regression coverage

Added five focused tests covering out-of-range percentages, non-finite values, non-positive decline thresholds, inconsistent severity thresholds, and valid boundary values.

## Scope

No default thresholds, risk scoring, learner history, class filtering, grading, persistence, or UI behavior changed. This prevents malformed threshold configuration from creating misleading analytics.

## Verification

Source ZIP integrity checked. Android compilation and unit-test execution were not performed in this environment.
