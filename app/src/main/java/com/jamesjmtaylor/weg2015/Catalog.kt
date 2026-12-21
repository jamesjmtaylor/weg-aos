package com.jamesjmtaylor.weg2015

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject

internal data class Catalog(val version: String, val records: List<Equipment>)

internal data class Fact(val label: String, val value: String)

internal data class SpecSection(
    val title: String,
    val facts: List<Fact> = emptyList(),
    val sections: List<SpecSection> = emptyList()
)

internal data class Equipment(
    val id: String,
    val model: String,
    val title: String,
    val role: String,
    val description: String,
    val domain: Tab,
    val origin: String,
    val introduced: String = "",
    val proliferation: String = "",
    val sections: List<SpecSection> = emptyList(),
    val photoCount: Int
) {
    fun photo(index: Int) = "photos/$id-$index.avif"

    fun matches(query: String) = listOf(model, title, role, origin).any {
        it.contains(query.trim(), ignoreCase = true)
    }
}

private fun readSections(entries: JSONArray?): List<SpecSection> {
    if (entries == null) return emptyList()
    return List(entries.length()) { index ->
        val entry = entries.getJSONObject(index)
        SpecSection(entry.getString("title"), readFacts(entry.optJSONArray("facts")), readSections(entry.optJSONArray("sections")))
    }
}

private fun readFacts(entries: JSONArray?): List<Fact> {
    if (entries == null) return emptyList()
    return List(entries.length()) { index ->
        val entry = entries.getJSONObject(index)
        Fact(entry.getString("label"), entry.getString("value"))
    }
}

internal fun readCatalog(assets: AssetManager): Catalog {
    val root = assets.open("catalog.json").bufferedReader().use { JSONObject(it.readText()) }
    val entries = root.getJSONArray("records")
    return Catalog(root.getString("version"), List(entries.length()) { index ->
        val entry = entries.getJSONObject(index)
        Equipment(
            id = entry.getString("id"),
            model = entry.getString("model"),
            title = entry.getString("title"),
            role = entry.getString("role"),
            description = entry.getString("description"),
            domain = Tab.valueOf(entry.getString("domain").uppercase()),
            origin = entry.getString("origin"),
            introduced = entry.optString("introduced"),
            proliferation = entry.optString("proliferation"),
            sections = readSections(entry.optJSONArray("sections")),
            photoCount = entry.getInt("photoCount")
        )
    })
}
