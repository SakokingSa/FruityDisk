package com.example.mangodisk.data

import android.content.Context
import com.example.mangodisk.storage.model.OperationRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class HistoryStore(context: Context) {
    private val file = File(context.filesDir, "history.json")

    suspend fun load(): List<OperationRecord> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        try {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        OperationRecord(
                            id = o.optString("id"),
                            action = o.optString("action"),
                            category = o.optString("category"),
                            itemsCount = o.optInt("itemsCount"),
                            freedBytes = o.optLong("freedBytes"),
                            failedCount = o.optInt("failedCount"),
                            timestampMs = o.optLong("timestampMs")
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun append(
        action: String,
        category: String,
        itemsCount: Int,
        freedBytes: Long,
        failedCount: Int
    ): List<OperationRecord> = withContext(Dispatchers.IO) {
        val current = load().toMutableList()
        current.add(
            0,
            OperationRecord(
                id = UUID.randomUUID().toString(),
                action = action,
                category = category,
                itemsCount = itemsCount,
                freedBytes = freedBytes,
                failedCount = failedCount,
                timestampMs = System.currentTimeMillis()
            )
        )
        val trimmed = current.take(100)
        save(trimmed)
        trimmed
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        if (file.exists()) file.delete()
    }

    private fun save(records: List<OperationRecord>) {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("action", r.action)
                    put("category", r.category)
                    put("itemsCount", r.itemsCount)
                    put("freedBytes", r.freedBytes)
                    put("failedCount", r.failedCount)
                    put("timestampMs", r.timestampMs)
                }
            )
        }
        file.writeText(arr.toString())
    }
}
