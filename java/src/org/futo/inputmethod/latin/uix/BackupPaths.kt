package org.futo.inputmethod.latin.uix

import java.io.File

/**
 * Where a file from a settings backup may be written. A backup can come from anyone, so an entry name must
 * not be able to point outside the folder it belongs to ("themes/../../shared_prefs/x").
 * Each function returns null for a name that has to be skipped.
 */
internal object BackupPaths {
    /** A file directly inside [dir]. */
    fun fileIn(dir: File, name: String): File? {
        val plain = name.isNotEmpty() && name != "." && name != ".." && name.none { it == '/' || it == '\u0000' }
        return if (plain) File(dir, name) else null
    }

    /** A file anywhere below [dir], for folder trees. */
    fun fileBelow(dir: File, path: String): File? {
        val root = dir.canonicalFile
        val target = File(root, path).canonicalFile
        return target.takeIf { it.path.startsWith(root.path + File.separator) }
    }

    /** "userdict/UserHistoryDictionary.<locale>/<file>" inside the app's [filesDir]. */
    fun userHistoryFile(filesDir: File, entryName: String): File? {
        val parts = entryName.split("/")
        if (parts.size != 3 || !parts[1].startsWith("UserHistoryDictionary")) return null
        val dictionaryDir = fileIn(filesDir, parts[1]) ?: return null
        return fileIn(dictionaryDir, parts[2])
    }
}
