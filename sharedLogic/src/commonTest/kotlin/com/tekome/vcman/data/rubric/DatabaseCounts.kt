package com.tekome.vcman.data.rubric

import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteStatement

internal suspend fun VcmanDatabase.count(
    table: String,
    column: String,
    value: String,
): Long =
    useReaderConnection { transactor ->
        transactor.usePrepared("SELECT COUNT(*) FROM $table WHERE $column = ?") { statement: SQLiteStatement ->
            statement.bindText(1, value)
            statement.step()
            statement.getLong(0)
        }
    }
