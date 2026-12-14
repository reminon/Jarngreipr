package jr.brian.jarnfe.themes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri

private const val PREFS = "jarn_system_videos"
private const val KEY_FOLDER = "folder"

/**
 * The folder holding a theme's system videos. They are too big to travel in a theme file, so the
 * player points Jarn at them and each theme names its files inside it.
 */
internal object JarnSystemVideos {
    private var loaded = false
    private var saved by mutableStateOf<Uri?>(null)

    fun folder(context: Context): Uri? {
        if (!loaded) {
            saved = prefs(context).getString(KEY_FOLDER, null)?.toUri()
            loaded = true
        }
        return saved
    }

    fun setFolder(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        prefs(context).edit { putString(KEY_FOLDER, uri.toString()) }
        saved = uri
        loaded = true
    }

    /** The folder's own name, for the settings row. */
    fun folderName(uri: Uri): String =
        DocumentsContract.getTreeDocumentId(uri).substringAfterLast(':').substringAfterLast('/')

    /** The document at [path] inside [tree], or null when it isn't there. Reads storage, so call it off the main thread. */
    fun find(context: Context, tree: Uri, path: String): String? = runCatching {
        val parts = path.split('/')
        if (parts.any { it.isBlank() || it == "." || it == ".." }) return null
        var id = DocumentsContract.getTreeDocumentId(tree)
        for (part in parts) id = child(context, tree, id, part) ?: return null
        DocumentsContract.buildDocumentUriUsingTree(tree, id).toString()
    }.getOrNull()

    private fun child(context: Context, tree: Uri, parent: String, name: String): String? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1).equals(name, ignoreCase = true)) return cursor.getString(0)
            }
        }
        return null
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
