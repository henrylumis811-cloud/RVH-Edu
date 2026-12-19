package com.henrylumis.rvhgrader.export

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvCellEncoderTest {
    @Test fun neutralizesFormulaLikeText() {
        assertEquals("\"'=HYPERLINK(\"\"https://example.com\"\")\"", CsvCellEncoder.encode("=HYPERLINK(\"https://example.com\")"))
        assertEquals("'+SUM(A1:A2)", CsvCellEncoder.encode("+SUM(A1:A2)"))
        assertEquals("'@mention", CsvCellEncoder.encode("@mention"))
        assertEquals("'\t=1+1", CsvCellEncoder.encode("\t=1+1"))
    }

    @Test fun neutralizesFormulaAfterLeadingWhitespace() {
        assertEquals("'  =1+1", CsvCellEncoder.encode("  =1+1"))
    }

    @Test fun preservesOrdinaryNegativeNumbersAndDashPlaceholder() {
        assertEquals("-12.5", CsvCellEncoder.encode("-12.5"))
        assertEquals("-", CsvCellEncoder.encode("-"))
    }

    @Test fun quotesAndEscapesCsvFieldsAfterNeutralization() {
        assertEquals("\"'=A,B\"", CsvCellEncoder.encode("=A,B"))
        assertEquals("\"Learner \"\"A\"\"\"", CsvCellEncoder.encode("Learner \"A\""))
    }
}
