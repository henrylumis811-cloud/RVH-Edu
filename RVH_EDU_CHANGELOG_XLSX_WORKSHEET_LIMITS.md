# RVH Edu – XLSX worksheet dimension validation

- Added explicit validation against Excel's worksheet limits: 1,048,576 rows and 16,384 columns.
- Class-results XLSX export validates the projected worksheet dimensions before allocating the worksheet data matrix or writing the workbook ZIP.
- Oversized Excel exports fail with a clear message recommending CSV, rather than producing a workbook with out-of-range cell references.
- CSV and PDF export paths are unchanged.
- Added focused unit tests for exact limits, over-limit dimensions, and invalid empty dimensions.
- Android build and unit-test execution were not performed in this environment.
