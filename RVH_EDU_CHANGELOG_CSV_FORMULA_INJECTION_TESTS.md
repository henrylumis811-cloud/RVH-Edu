# RVH Edu – CSV spreadsheet formula safety

- Added focused regression tests for the existing CSV cell encoder's spreadsheet-formula neutralization.
- Covers formula-like values beginning with `=`, `+`, `@`, and tab, including values preceded by whitespace.
- Confirms ordinary negative numeric values and the dash placeholder remain unchanged.
- Confirms CSV quoting and embedded-quote escaping still work after neutralization.
- No production export behavior changed in this step; the implementation was already present and is now protected by explicit regression tests.
- Android build and unit-test execution were not performed in this environment.
