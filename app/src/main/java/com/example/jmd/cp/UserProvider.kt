package com.example.jmd.cp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.example.jmd.database.entity.AppDatabase
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking

class UserProvider : ContentProvider() {

    private lateinit var db: AppDatabase

    companion object {

        const val AUTHORITY =
            "com.example.appa.provider"

        const val USERS = 1

        val uriMatcher =
            UriMatcher(UriMatcher.NO_MATCH).apply {

                addURI(
                    AUTHORITY,
                    "users",
                    USERS
                )
            }
    }

    override fun onCreate(): Boolean {

        val appContext = context?.applicationContext ?: return false

        val hiltEntryPoint =
            EntryPointAccessors.fromApplication(
                appContext,
                UserProviderEntryPoint::class.java
            )

        db = hiltEntryPoint.appDatabase()

        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {

        return runBlocking {

            when (uriMatcher.match(uri)) {


                USERS -> {

                    val dao = db.invoiceDao()

                    val invoice = dao.getLatestInvoice().firstOrNull()

                    val cursor =
                        MatrixCursor(
                            arrayOf("id", "name")
                        )

                    invoice?.items?.forEach {

                        cursor.addRow(
                            arrayOf<Any>(
                                it.id,
                                it.name
                            )
                        )
                    }

                    cursor
                }

                else -> {
                    throw IllegalArgumentException(
                        "Unknown URI: $uri"
                    )
                }
            }
        }
    }

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?
    ): Uri? = null

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}