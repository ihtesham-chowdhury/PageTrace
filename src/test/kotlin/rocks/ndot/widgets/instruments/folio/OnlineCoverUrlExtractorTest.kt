package rocks.ndot.widgets.instruments.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnlineCoverUrlExtractorTest {
    @Test fun extractsGoogleImageResultUrl() {
        assertEquals("https://books.example/cover.jpg", OnlineCoverUrlExtractor.extractDirectImageUrl("https://www.google.com/imgres?imgurl=https%3A%2F%2Fbooks.example%2Fcover.jpg"))
    }

    @Test fun extractsBingMediaUrl() {
        assertEquals("https://books.example/cover.jpg", OnlineCoverUrlExtractor.extractDirectImageUrl("https://www.bing.com/images/search?mediaurl=https%3A%2F%2Fbooks.example%2Fcover.jpg"))
    }

    @Test fun acceptsDataImages() {
        assertEquals("data:image/png;base64,AAAA", OnlineCoverUrlExtractor.extractDirectImageUrl("data:image/png;base64,AAAA"))
    }

    @Test fun resolvesProtocolRelativeImages() {
        assertEquals("https://books.example/cover.jpg", OnlineCoverUrlExtractor.extractDirectImageUrl("//books.example/cover.jpg"))
    }

    @Test fun rejectsFaviconAndUnrecognizedSchemes() {
        assertNull(OnlineCoverUrlExtractor.extractDirectImageUrl("https://example.com/favicon.ico"))
        assertNull(OnlineCoverUrlExtractor.extractDirectImageUrl("javascript:alert(1)"))
    }
}
