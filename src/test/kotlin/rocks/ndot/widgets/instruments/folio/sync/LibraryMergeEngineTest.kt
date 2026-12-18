package rocks.ndot.widgets.instruments.folio.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import rocks.ndot.widgets.instruments.folio.BookItem
import rocks.ndot.widgets.instruments.folio.DeletedBookTombstone
import rocks.ndot.widgets.instruments.folio.ReadingSessionLog

class LibraryMergeEngineTest {
    private fun payload(books: List<BookItem> = emptyList(), sessions: List<ReadingSessionLog> = emptyList(), tombstones: List<DeletedBookTombstone> = emptyList()) =
        SyncLibraryPayload(sourceAppId = "test", books = books, sessions = sessions, tombstones = tombstones)

    @Test fun keepsBooksAddedOnEitherDevice() {
        val merged = LibraryMergeEngine.merge(payload(listOf(BookItem(id="local", title="L", author="A", totalPages=20))), payload(listOf(BookItem(id="remote", title="R", author="A", totalPages=20))))
        assertEquals(setOf("local", "remote"), merged.books.map { it.id }.toSet())
    }

    @Test fun newerBookProgressWins() {
        val merged = LibraryMergeEngine.merge(payload(listOf(BookItem(id="b", title="T", author="A", totalPages=100, currentPage=20, updatedAtEpochMillis=20))), payload(listOf(BookItem(id="b", title="T", author="A", totalPages=100, currentPage=60, updatedAtEpochMillis=60))))
        assertEquals(60, merged.books.single().currentPage)
    }

    @Test fun unionsSessionsByIdWithoutCollapsingDistinctSessions() {
        val book = BookItem(id="b", title="T", author="A", totalPages=100)
        val session = ReadingSessionLog(id="1", bookId="b", timestampMillis=1234, startPage=1, endPage=10, durationMinutes=5)
        val merged = LibraryMergeEngine.merge(payload(books=listOf(book), sessions=listOf(session)), payload(books=listOf(book), sessions=listOf(session, session.copy(id="other"))))
        assertEquals(setOf("1", "other"), merged.sessions.map { it.id }.toSet())
        assertEquals(2, merged.sessions.size)
    }
    @Test fun deletionTombstoneWinsOverOlderBook() {
        val book = BookItem(id="b", title="T", author="A", totalPages=100, updatedAtEpochMillis=10)
        val merged = LibraryMergeEngine.merge(payload(books=listOf(book)), payload(tombstones=listOf(DeletedBookTombstone("b", 11))))
        assertTrue(merged.books.isEmpty())
    }

    @Test fun emptyOrCorruptRemoteFallsBackToLocal() {
        val local = payload(listOf(BookItem(id="b", title="T", author="A", totalPages=100)))
        assertEquals("b", LibraryMergeEngine.merge(local, payload()).books.single().id)
        assertTrue(runCatching { SyncLibraryPayload.fromJson("{") }.isFailure)
    }
}
