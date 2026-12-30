package com.bisel.launcher

import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract.Document
import androidx.core.content.FileProvider

/**
 * Los juegos que Bisel presta a cada emulador. FileProvider se calla las columnas que no conoce y descoloca las demás:
 * Eden (desde el 17 de diciembre de 2026) pide también el identificador y el tipo, los lee por su posición y, si no
 * están donde los pidió, da el juego por inexistente. Aquí salen todas las que se piden, y en el mismo orden.
 */
class Prestados : FileProvider() {
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        if (projection == null) return super.query(uri, null, selection, selectionArgs, sortOrder)
        return MatrixCursor(projection, 1).apply {
            super@Prestados.query(uri, arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE), null, null, null).use { c ->
                if (!c.moveToFirst()) return@use
                addRow(projection.map {
                    when (it) {
                        Document.COLUMN_DISPLAY_NAME -> c.getString(0)
                        Document.COLUMN_SIZE -> c.getLong(1)
                        Document.COLUMN_MIME_TYPE -> getType(uri)
                        Document.COLUMN_DOCUMENT_ID -> uri.path
                        else -> null
                    }
                })
            }
        }
    }
}
