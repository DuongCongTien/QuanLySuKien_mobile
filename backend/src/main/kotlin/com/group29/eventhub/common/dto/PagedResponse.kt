package com.group29.eventhub.common.dto

import org.springframework.data.domain.Page

data class PagedResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
) {
    companion object {
        fun <T> from(pageData: Page<T>): PagedResponse<T> = PagedResponse(
            items = pageData.content,
            page = pageData.number,
            size = pageData.size,
            totalElements = pageData.totalElements,
            totalPages = pageData.totalPages,
            hasNext = pageData.hasNext()
        )
    }
}
