package org.futo.inputmethod.latin.uix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class BackupPathsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `plain file name is placed directly in the folder`() {
        val dir = temp.newFolder("themes")

        assertEquals(File(dir, "my theme..v2.zip"), BackupPaths.fileIn(dir, "my theme..v2.zip"))
    }

    @Test
    fun `names that are not a plain file name are rejected`() {
        val dir = temp.newFolder("themes")

        listOf("", ".", "..", "../x", "a/b", "a/../../x", "/etc/x", "x/", "a\u0000b").forEach {
            assertNull("\"$it\" must be rejected", BackupPaths.fileIn(dir, it))
        }
    }

    @Test
    fun `nested path stays below the folder`() {
        val dir = temp.newFolder("rime")

        assertEquals(
            File(dir.canonicalFile, "build/luna.bin"),
            BackupPaths.fileBelow(dir, "build/luna.bin")
        )
    }

    @Test
    fun `nested paths leading outside the folder are rejected`() {
        val dir = temp.newFolder("rime")
        temp.newFolder("rime-other")

        listOf("", ".", "..", "../x", "a/../../x", "../rime-other/x").forEach {
            assertNull("\"$it\" must be rejected", BackupPaths.fileBelow(dir, it))
        }
    }

    @Test
    fun `nested path through a link leading outside is rejected`() {
        val dir = temp.newFolder("rime")
        val outside = temp.newFolder("outside")
        Files.createSymbolicLink(File(dir, "link").toPath(), outside.toPath())

        assertNull(BackupPaths.fileBelow(dir, "link/x"))
    }

    @Test
    fun `typing history entry maps into its dictionary folder`() {
        val files = temp.newFolder("files")

        assertEquals(
            File(files, "UserHistoryDictionary.en_US/UserHistoryDictionary.en_US.body"),
            BackupPaths.userHistoryFile(files, "userdict/UserHistoryDictionary.en_US/UserHistoryDictionary.en_US.body")
        )
    }

    @Test
    fun `typing history entry cannot write into other folders`() {
        val files = temp.newFolder("files")

        listOf(
            "userdict/../x",
            "userdict/clipboardfiles/x",
            "userdict/UserHistoryDictionary.en/..",
            "userdict/UserHistoryDictionary.en",
            "userdict/UserHistoryDictionary.en/a/b",
        ).forEach {
            assertNull("\"$it\" must be rejected", BackupPaths.userHistoryFile(files, it))
        }
    }
}
