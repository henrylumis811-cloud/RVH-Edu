package com.henrylumis.rvhgrader.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class XlsxWorksheetLimitsTest {
    @Test fun acceptsExcelMaximumDimensions() {
        XlsxWorksheetLimits.validate(1_048_576L, 16_384L)
        assertEquals(1_048_576, XlsxWorksheetLimits.MAX_ROWS)
        assertEquals(16_384, XlsxWorksheetLimits.MAX_COLUMNS)
    }

    @Test fun rejectsTooManyRowsWithCsvGuidance() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            XlsxWorksheetLimits.validate(1_048_577L, 10L)
        }
        assert(error.message.orEmpty().contains("CSV"))
    }

    @Test fun rejectsTooManyColumnsWithCsvGuidance() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            XlsxWorksheetLimits.validate(10L, 16_385L)
        }
        assert(error.message.orEmpty().contains("CSV"))
    }

    @Test fun rejectsEmptyOrInvalidDimensions() {
        assertThrows(IllegalArgumentException::class.java) { XlsxWorksheetLimits.validate(0L, 1L) }
        assertThrows(IllegalArgumentException::class.java) { XlsxWorksheetLimits.validate(1L, 0L) }
    }
}
