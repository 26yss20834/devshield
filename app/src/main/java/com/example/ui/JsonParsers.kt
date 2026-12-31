package com.example.ui

import com.example.data.BoxModelValues
import com.example.data.DomNode
import com.example.data.NetworkEntry
import com.example.data.NetworkResourceType
import com.example.data.SelectedDomDetail
import com.example.data.StorageEntry
import com.example.data.StorageScope
import com.example.engine.UrlUtils
import org.json.JSONArray
import org.json.JSONObject

object JsonParsers {

    fun parseDomTree(json: String): List<DomNode> {
        return try {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val attrsJson = obj.optJSONObject("attrs")
                    val attrs = buildMap {
                        if (attrsJson != null) {
                            val keys = attrsJson.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                put(k, attrsJson.optString(k))
                            }
                        }
                    }
                    add(
                        DomNode(
                            path = obj.optString("path"),
                            tag = obj.optString("tag"),
                            idAttr = obj.optString("idAttr"),
                            classAttr = obj.optString("classAttr"),
                            textPreview = obj.optString("textPreview"),
                            attrs = attrs,
                            depth = obj.optInt("depth", 0),
                            hasChildren = obj.optBoolean("hasChildren", false),
                            isExpanded = obj.optInt("depth", 0) <= 3,
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseSelectedDomDetail(json: String): SelectedDomDetail? {
        return try {
            val obj = JSONObject(json)
            fun readMap(key: String): Map<String, String> {
                val sub = obj.optJSONObject(key) ?: return emptyMap()
                return buildMap {
                    val keys = sub.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, sub.optString(k))
                    }
                }
            }
            val bm = obj.optJSONObject("boxModel")
            val boxModel = if (bm != null) {
                BoxModelValues(
                    width = bm.optInt("width"),
                    height = bm.optInt("height"),
                    marginTop = bm.optInt("marginTop"),
                    marginRight = bm.optInt("marginRight"),
                    marginBottom = bm.optInt("marginBottom"),
                    marginLeft = bm.optInt("marginLeft"),
                    borderTop = bm.optInt("borderTop"),
                    borderRight = bm.optInt("borderRight"),
                    borderBottom = bm.optInt("borderBottom"),
                    borderLeft = bm.optInt("borderLeft"),
                    paddingTop = bm.optInt("paddingTop"),
                    paddingRight = bm.optInt("paddingRight"),
                    paddingBottom = bm.optInt("paddingBottom"),
                    paddingLeft = bm.optInt("paddingLeft"),
                )
            } else {
                BoxModelValues()
            }
            SelectedDomDetail(
                selector = obj.optString("selector"),
                tag = obj.optString("tag"),
                outerHtml = obj.optString("outerHtml"),
                inlineStyles = readMap("inlineStyles"),
                computedStyles = readMap("computedStyles"),
                attributes = readMap("attributes"),
                boxModel = boxModel,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseStorageEntries(scopeName: String, json: String): List<StorageEntry> {
        val scope = when (scopeName) {
            "SESSION" -> StorageScope.SESSION
            "COOKIES" -> StorageScope.COOKIES
            else -> StorageScope.LOCAL
        }
        return try {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        StorageEntry(
                            key = obj.optString("key"),
                            value = obj.optString("value"),
                            scope = scope,
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseJsNetworkEvent(id: Long, json: String, sessionStartMs: Long): NetworkEntry? {
        return try {
            val obj = JSONObject(json)
            val url = obj.optString("url")
            if (url.isBlank()) return null
            val status = obj.optInt("status", 0)
            NetworkEntry(
                id = id,
                url = url,
                name = UrlUtils.extractFileName(url),
                domain = UrlUtils.extractDomain(url).ifBlank { if (url.startsWith("data:")) "data-uri" else "local" },
                method = obj.optString("method", "GET"),
                resourceType = NetworkResourceType.XHR,
                statusCode = status,
                statusText = obj.optString("statusText", if (status == 0) "Blocked/Err" else "OK"),
                startOffsetMs = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L),
                durationMs = obj.optLong("durationMs", 0L),
                sizeBytes = obj.optLong("sizeBytes", -1L),
                isBlocked = status == 0,
                blockReason = if (status == 0) "blocked:devshield" else "",
                requestPayload = obj.optString("payload"),
                responsePreview = obj.optString("responsePreview"),
            )
        } catch (_: Exception) {
            null
        }
    }
}
