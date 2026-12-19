package com.henrylumis.rvhgrader.export

import org.junit.Assert.assertThrows
import org.junit.Test

class XlsxCellTextLimitsTest {
    @Test fun acceptsTextAtExcelCellLimit() {
        XlsxCellTextLimits.validate(listOf(listOf("x".repeat(XlsxCellTextLimits.MAX_CHARACTERS))))
    }

    @Test fun rejectsTextBeyondExcelCellLimitWithCsvGuidance() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            XlsxCellTextLimits.validate(listOf(listOf("x".repeat(XlsxCellTextLimits.MAX_CHARACTERS + 1))))
        }
        assert(error.message.orEmpty().contains("CSV"))
        assert(error.message.orEmpty().contains("row 1, column 1"))
    }

    @Test fun validatesEveryCellAndAllowsNumericValues() {
        XlsxCellTextLimits.validate(listOf(listOf(42, "valid"), listOf("also valid", 10.5)))
    }
}
