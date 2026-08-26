package com.musically.studio.auth

import org.junit.Test
import org.junit.Assert.assertFalse
import java.io.File

class NoMockAuthTest {
    @Test
    fun testNoMockEmailAssigned() {
        // Read the MainViewModel+Auth.kt file and assert it doesn't contain the mock fallback
        val authFile = File("src/androidMain/kotlin/com/musically/studio/ui/MainViewModel+Auth.kt")
        if (authFile.exists()) {
            val content = authFile.readText()
            assertFalse(
                "File contains forbidden mock email generation pattern '@noemail.com'",
                content.contains("@noemail.com")
            )
        } else {
            // Depending on where gradle runs this test, path might need adjustment
            val fallback = File("shared/src/androidMain/kotlin/com/musically/studio/ui/MainViewModel+Auth.kt")
            if (fallback.exists()) {
                val content = fallback.readText()
                assertFalse(
                    "File contains forbidden mock email generation pattern '@noemail.com'",
                    content.contains("@noemail.com")
                )
            }
        }
    }
}
