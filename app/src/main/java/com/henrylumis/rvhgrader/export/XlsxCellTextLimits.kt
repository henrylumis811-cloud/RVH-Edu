package com.henrylumis.rvhgrader.export

/** Excel's maximum text length for a single worksheet cell. */
internal object XlsxCellTextLimits {
    const val MAX_CHARACTERS = 32_767

    fun validate(rows: List<List<Any>>) {
        rows.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { columnIndex, value ->
                val text = value as? String ?: return@forEachIndexed
                require(text.length <= MAX_CHARACTERS) {
                    "A text value in the Excel export exceeds the cell limit ($MAX_CHARACTERS characters) " +
                        "at row ${rowIndex + 1}, column ${columnIndex + 1}. Export as CSV instead."
                }
            }
        }
    }
}
