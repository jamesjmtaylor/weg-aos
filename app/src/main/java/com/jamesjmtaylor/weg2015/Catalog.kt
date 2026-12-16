package com.jamesjmtaylor.weg2015

import android.content.res.AssetManager
import org.json.JSONObject

internal data class Catalog(val version: String, val records: List<Equipment>)

internal data class Equipment(
    val id: String,
    val model: String,
    val title: String,
    val role: String,
    val description: String,
    val domain: Tab,
    val origin: String,
    val dimensions: Map<String, String>,
    val photoCount: Int
) {
    fun photo(index: Int) = "photos/$id-$index.avif"

    fun matches(query: String) = listOf(model, title, role, origin).any {
        it.contains(query.trim(), ignoreCase = true)
    }
}

internal fun readCatalog(assets: AssetManager): Catalog {
    val root = assets.open("catalog.json").bufferedReader().use { JSONObject(it.readText()) }
    val entries = root.getJSONArray("records")
    return Catalog(root.getString("version"), List(entries.length()) { index ->
        val entry = entries.getJSONObject(index)
        val dimensions = entry.getJSONObject("dimensions")
        Equipment(
            id = entry.getString("id"),
            model = entry.getString("model"),
            title = entry.getString("title"),
            role = entry.getString("role"),
            description = entry.getString("description"),
            domain = Tab.valueOf(entry.getString("domain").uppercase()),
            origin = entry.getString("origin"),
            dimensions = dimensions.keys().asSequence().associateWith { dimensions.getString(it) },
            photoCount = entry.getInt("photoCount")
        )
    })
}
