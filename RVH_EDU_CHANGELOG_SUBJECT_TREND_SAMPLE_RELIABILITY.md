# Subject trend sample reliability

- Subject period averages now give each learner one contribution per subject and period, even if malformed data contains duplicate marks.
- Invalid mark scales and out-of-range marks are excluded instead of being interpreted as zero or distorting the average.
- Trend signals expose first/latest contributing learner counts and whether the sample size changed.
- The class analytics screen warns teachers to compare cautiously when the contributing sample size differs between the first and latest periods.
- Added regression coverage for changing sample sizes, duplicate-safe learner contribution, and invalid mark scales.
