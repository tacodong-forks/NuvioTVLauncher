package com.nuvio.tv.ui.screens.collection

import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.ContentType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NextPageAskTest {
    private val row = CatalogRow(
        addonId = "addon", addonName = "Addon", addonBaseUrl = "https://example.com",
        catalogId = "one", catalogName = "One", type = ContentType.MOVIE, items = emptyList()
    )
    private val ask = NextPageAsk()

    @Test fun `a page that failed is not asked for again when the loading card goes`() {
        assertTrue(ask.due(19, 20, 1, row))
        assertFalse(ask.due(20, 20, 1, row.copy(isLoading = true)))
        repeat(3) {
            assertFalse(ask.due(20, 20, 1, row))
            assertFalse(ask.due(19, 20, 1, row))
        }
    }

    @Test fun `scrolling asks for a failed page again`() {
        assertTrue(ask.due(19, 20, 1, row))
        assertTrue(ask.due(14, 20, 1, row))
        assertTrue(ask.due(19, 20, 1, row))
    }

    @Test fun `a page that came in without new titles is followed by the next`() {
        assertTrue(ask.due(19, 20, 1, row))
        assertTrue(ask.due(19, 20, 2, row))
    }

    @Test fun `nothing is asked for far from the end or after the last page`() {
        assertFalse(ask.due(5, 20, 1, row))
        assertFalse(ask.due(19, 20, 1, row.copy(hasMore = false)))
        assertFalse(ask.due(0, 0, 0, row))
    }
}
