package com.nuvio.tv.ui.screens.collection

import com.nuvio.tv.domain.model.CatalogRow

/**
 * When a collection's grid asks for its next page by itself: near the end, once for each place and page. A page that
 * failed leaves both as they were, so it is only asked for again after a scroll, not each time the loading card goes.
 */
internal class NextPageAsk {
    private var asked: Pair<Int, Int>? = null

    /** [lastVisible] may be the loading card, which counts as the last item. [pagesLoaded]: of all the tabs together. */
    fun due(lastVisible: Int, itemCount: Int, pagesLoaded: Int, row: CatalogRow?): Boolean {
        if (row == null || !row.hasMore || row.isLoading || itemCount == 0) return false
        val last = lastVisible.coerceAtMost(itemCount - 1)
        if (last < itemCount - LOAD_AHEAD) return false
        val now = last to pagesLoaded
        if (now == asked) return false
        asked = now
        return true
    }

    private companion object {
        const val LOAD_AHEAD = 10
    }
}
