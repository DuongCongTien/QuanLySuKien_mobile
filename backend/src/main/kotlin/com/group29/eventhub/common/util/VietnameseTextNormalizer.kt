package com.group29.eventhub.common.util

import java.text.Normalizer

object VietnameseTextNormalizer {
    private val COMBINING_DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalizeForSearch(input: String): String {
        val decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return COMBINING_DIACRITICS.replace(decomposed, "")
            .replace('đ', 'd')
            .replace('Đ', 'd')
            .lowercase()
    }
}
