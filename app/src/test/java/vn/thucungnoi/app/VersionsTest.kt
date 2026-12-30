package vn.thucungnoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    @Test fun readsTheTagFromTheRedirect() {
        assertEquals("2.1.0", Versions.fromTag("https://github.com/a/b/releases/tag/v2.1.0"))
        assertNull(Versions.fromTag("https://github.com/a/b/releases"))
        assertNull(Versions.fromTag("https://github.com/a/b/releases/tag/v2.1.0/../x"))
    }

    @Test fun readsTheMirrorOnlyWhenWellFormed() {
        val sha = "a1".repeat(32)
        assertEquals("2.2.0" to sha, Versions.fromMirror("""{ "version": "2.2.0", "sha256": "$sha" }"""))
        assertNull(Versions.fromMirror("""{"version":"2.2.0/../x","sha256":"$sha"}"""))
        assertNull(Versions.fromMirror("""{"version":"2.2.0","sha256":"a1"}"""))
        assertNull(Versions.fromMirror("404: Not Found"))
    }

    @Test fun comparesByNumberNotByText() {
        assertTrue(Versions.newer("2.10.0", "2.9.9")); assertTrue(Versions.newer("3.0.0", "2.9.9"))
        assertFalse(Versions.newer("2.1.0", "2.1.0")); assertFalse(Versions.newer("2.0.9", "2.1.0"))
    }
}
