package com.koscribe.prototype

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Private on-device record of completed, user-approved Korean outputs. */
internal class EarTranslationStore private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext, "ear_translations.db", null, 1) {
    companion object {
        private val lock = Any()
        private var instance: EarTranslationStore? = null
        fun get(context: Context): EarTranslationStore = synchronized(lock) {
            instance ?: EarTranslationStore(context).also { instance = it }
        }
    }
    private val app = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE sentences (_id INTEGER PRIMARY KEY AUTOINCREMENT, draft_id TEXT NOT NULL UNIQUE, korean TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun isEnabled(): Boolean = app.getSharedPreferences("ear_translation_link", Context.MODE_PRIVATE)
        .getBoolean("save_enabled", false)

    fun setEnabled(enabled: Boolean) = synchronized(lock) {
        check(app.getSharedPreferences("ear_translation_link", Context.MODE_PRIVATE).edit()
            .putBoolean("save_enabled", enabled).commit()) { "Could not update Ear Test consent" }
        if (!enabled) app.revokeUriPermission(EarTranslationContract.URI,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun save(draftId: String, korean: String) {
        synchronized(lock) {
            if (!isEnabled()) return
            writableDatabase.insertWithOnConflict("sentences", null, ContentValues().apply {
                put("draft_id", draftId)
                put("korean", korean)
            }, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    fun page(afterId: Long): Cursor = readableDatabase.query("sentences",
        EarTranslationContract.COLUMNS, "_id > ?", arrayOf(afterId.toString()),
        null, null, "_id ASC", EarTranslationContract.PAGE_SIZE.toString())
}
