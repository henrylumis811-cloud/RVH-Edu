# Quick Grading retirement

- Removed the Quick Grading route from the screen enum and navigation state surface.
- Removed its dedicated Compose screen and the MainActivity save/export/compatibility adapter that existed only for that screen.
- Removed the obsolete Quick Grading UI contract script and its CI invocation.
- Updated navigation coverage to exercise the remaining Bulk Marks route.
- Retained legacy gradebook models, repositories, backup code, and migration code where they still support existing data; these are not Quick Grading-only and must not be deleted as part of this UI retirement.
- Mark Sheet remains the individual learner workflow; Bulk Marks remains the class-wide subject workflow.

Validation: source-reference checks and selected Python CI contracts were run. Android compilation was not run because this archive has no Gradle wrapper and Gradle is unavailable in the environment. Two pre-existing source-contract checks currently fail: `check_professional_ui_design.py` expects the older "Active learners" wording, and `check_v187_historical_analytics_and_error_routing.py` reports a class-export filtering assertion. These were not changed as part of this focused removal.
