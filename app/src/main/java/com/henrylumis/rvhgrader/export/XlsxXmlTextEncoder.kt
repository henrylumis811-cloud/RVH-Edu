package com.henrylumis.rvhgrader.export

/** Escapes untrusted spreadsheet text and removes characters forbidden by XML 1.0. */
object XlsxXmlTextEncoder {
    /** Spreadsheet readers may trim boundary whitespace unless the cell text opts in to preservation. */
    fun requiresPreservedWhitespace(value: String): Boolean =
        value.firstOrNull()?.isWhitespace() == true || value.lastOrNull()?.isWhitespace() == true

    fun encode(value: String): String {
        val validXmlText = buildString(value.length) {
            var index = 0
            while (index < value.length) {
                val codePoint = Character.codePointAt(value, index)
                val charCount = Character.charCount(codePoint)
                val valid = codePoint == 0x9 || codePoint == 0xA || codePoint == 0xD ||
                    codePoint in 0x20..0xD7FF || codePoint in 0xE000..0xFFFD ||
                    codePoint in 0x10000..0x10FFFF
                if (valid) appendCodePoint(codePoint)
                index += charCount
            }
        }
        return validXmlText.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}
