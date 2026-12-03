package com.henrylumis.rvhgrader.export

/** Excel worksheet dimensions defined by the XLSX format. */
internal object XlsxWorksheetLimits {
    const val MAX_ROWS = 1_048_576
    const val MAX_COLUMNS = 16_384

    fun validate(rowCount: Long, columnCount: Long) {
        require(rowCount in 1L..MAX_ROWS.toLong()) {
            "This export exceeds Excel's worksheet row limit ($MAX_ROWS). Export as CSV instead."
        }
        require(columnCount in 1L..MAX_COLUMNS.toLong()) {
            "This export exceeds Excel's worksheet column limit ($MAX_COLUMNS). Export as CSV instead."
        }
    }
}
