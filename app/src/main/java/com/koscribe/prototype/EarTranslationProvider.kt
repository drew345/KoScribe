package com.koscribe.prototype

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder

/** Read-only URI-grant surface. The caller must be the known Ear Test build. */
class EarTranslationProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        require(uri == EarTranslationContract.URI) { "Unknown URI" }
        require(EarTranslationContract.validProjection(projection)) {
            "Only _id and korean are available"
        }
        val afterId = EarTranslationContract.afterId(selection, selectionArgs, sortOrder)
        val app = requireNotNull(context)
        val caller = Binder.getCallingUid()
        val packages = app.packageManager.getPackagesForUid(caller).orEmpty()
        if (!EarTranslationContract.trustedCaller(packages,
                EarTranslationLinkActivity.trustedEarTest(app.packageManager)))
            throw SecurityException("Ear Test caller required")
        val store = EarTranslationStore.get(app)
        if (!store.isEnabled()) throw SecurityException("Ear Test link disabled")
        return store.page(afterId).apply { setNotificationUri(app.contentResolver, uri) }
    }

    override fun getType(uri: Uri): String? {
        require(uri == EarTranslationContract.URI)
        return "vnd.android.cursor.dir/vnd.com.koscribe.korean-sentence"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw SecurityException("Read only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw SecurityException("Read only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?,
        selectionArgs: Array<out String>?): Int = throw SecurityException("Read only")
}
