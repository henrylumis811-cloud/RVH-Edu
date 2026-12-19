# RVH Edu change: subject trend maximum-mark normalization regression test

- Added a regression test confirming subject trends compare percentages rather than raw marks when assessment maximum marks differ.
- The test verifies 45/50 and 90/100 both produce 90%, with no false improvement or decline.
- No production logic changed: existing trend calculations already normalize marks by each mark's maximum.
- Android compilation and unit tests were not run in this environment.
