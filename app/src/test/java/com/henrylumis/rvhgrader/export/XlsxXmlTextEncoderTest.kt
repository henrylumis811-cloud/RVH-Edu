package com.henrylumis.rvhgrader.export

import org.junit.Assert.assertEquals
import org.junit.Test

class XlsxXmlTextEncoderTest {
    @Test fun escapesXmlMarkup() {
        assertEquals("A &amp; B &lt;C&gt; &quot;D&quot;", XlsxXmlTextEncoder.encode("A & B <C> \"D\""))
    }

    @Test fun removesCharactersForbiddenByXml10() {
        assertEquals("LearnerName", XlsxXmlTextEncoder.encode("Learner\u0000Name\u0001"))
    }

    @Test fun preservesAllowedWhitespaceAndSupplementaryCharacters() {
        assertEquals("A\tB\nC 😀", XlsxXmlTextEncoder.encode("A\tB\nC 😀"))
    }

    @Test fun removesUnpairedSurrogates() {
        assertEquals("AB", XlsxXmlTextEncoder.encode("A\uD800B"))
    }

    @Test fun requestsWhitespacePreservationOnlyAtCellBoundaries() {
        assertEquals(true, XlsxXmlTextEncoder.requiresPreservedWhitespace("  Learner"))
        assertEquals(true, XlsxXmlTextEncoder.requiresPreservedWhitespace("Learner  "))
        assertEquals(false, XlsxXmlTextEncoder.requiresPreservedWhitespace("Learner Name"))
        assertEquals(false, XlsxXmlTextEncoder.requiresPreservedWhitespace(""))
    }
}
