package com.lectoscan.scan

import android.graphics.Rect
import org.json.JSONArray
import org.json.JSONObject

data class LineModel(val rect: Rect, val text: String)

data class TextBlockModel(
    val rect: Rect,
    val text: String,
    val lines: List<LineModel>,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("l", rect.left)
        put("t", rect.top)
        put("r", rect.right)
        put("b", rect.bottom)
        put("text", text)
        put("lines", JSONArray().also { arr ->
            lines.forEach { line ->
                arr.put(JSONObject().apply {
                    put("l", line.rect.left)
                    put("t", line.rect.top)
                    put("r", line.rect.right)
                    put("b", line.rect.bottom)
                    put("text", line.text)
                })
            }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): TextBlockModel = TextBlockModel(
            rect = Rect(o.getInt("l"), o.getInt("t"), o.getInt("r"), o.getInt("b")),
            text = o.getString("text"),
            lines = o.optJSONArray("lines")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val l = arr.getJSONObject(i)
                    LineModel(
                        Rect(l.getInt("l"), l.getInt("t"), l.getInt("r"), l.getInt("b")),
                        l.getString("text")
                    )
                }
            } ?: emptyList()
        )

        fun listToJson(blocks: List<TextBlockModel>): String =
            JSONArray().also { arr -> blocks.forEach { arr.put(it.toJson()) } }.toString()

        fun listFromJson(json: String): List<TextBlockModel> {
            val arr = JSONArray(json)
            return (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }
    }
}

data class OcrResult(
    val text: String,
    val blocks: List<TextBlockModel>,
    val charCount: Int,
)
