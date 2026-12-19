# Academic history deterministic ordering

- Made enrolment timeline ordering deterministic when year and class match by sorting stream and enrollment ID.
- Made assessment ordering deterministic when term, section, and label match by sorting assessment ID.
- Added a regression test for tied enrolments and assessment labels.
- No history records or academic calculations are modified.
