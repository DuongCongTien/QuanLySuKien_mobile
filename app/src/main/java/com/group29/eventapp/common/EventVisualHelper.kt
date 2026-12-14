package com.group29.eventapp.common

import android.widget.ImageView
import androidx.annotation.DrawableRes
import coil.load
import com.group29.eventapp.BuildConfig
import com.group29.eventapp.R
import java.util.Calendar
import java.util.Date

/**
 * Centralized visual styling helpers for Event cover artwork, date badges, and user avatars.
 */
object EventVisualHelper {

    fun resolveMediaUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("content://") || trimmed.startsWith("file://")) {
            trimmed
        } else {
            "${BuildConfig.API_BASE_URL.trimEnd('/')}/${trimmed.trimStart('/')}"
        }
    }

    @DrawableRes
    fun categoryCoverDrawable(category: String?): Int {
        val norm = category.orEmpty().lowercase()
        return when {
            norm.contains("trí tuệ") || norm.contains("ai") -> R.drawable.bg_cover_ai
            norm.contains("đám mây") || norm.contains("cloud") || norm.contains("devops") -> R.drawable.bg_cover_cloud
            norm.contains("khởi nghiệp") || norm.contains("startup") -> R.drawable.bg_cover_startup
            norm.contains("giáo dục") || norm.contains("hướng nghiệp") -> R.drawable.bg_cover_education
            norm.contains("kỹ năng") || norm.contains("nghề nghiệp") -> R.drawable.bg_cover_career
            else -> R.drawable.bg_cover_tech
        }
    }

    /**
     * Load remote cover image via Coil if available; otherwise apply curated category artwork.
     */
    fun bindEventCover(imageView: ImageView, coverUrl: String?, category: String?) {
        val fallback = categoryCoverDrawable(category)
        val resolved = resolveMediaUrl(coverUrl)
        if (resolved.isNullOrBlank()) {
            imageView.setImageResource(fallback)
        } else {
            imageView.load(resolved) {
                crossfade(true)
                placeholder(fallback)
                error(fallback)
            }
        }
    }

    fun formatDayOfMonth(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { time = Date(timestampMillis) }
        return String.format("%02d", cal.get(Calendar.DAY_OF_MONTH))
    }

    fun formatShortMonthVi(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { time = Date(timestampMillis) }
        return "TH${cal.get(Calendar.MONTH) + 1}"
    }

    fun buildInitials(fullName: String?): String {
        val parts = fullName.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "EH"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }
}
