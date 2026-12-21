import groovy.json.JsonOutput
import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}

android {
    namespace = "com.jamesjmtaylor.weg2015"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.jamesjmtaylor.weg2015"
        minSdk = 33
        targetSdk = 37
        versionCode = 22
        versionName = "2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

abstract class PrepareCatalog : DefaultTask() {
    @get:InputFile abstract val editorial: RegularFileProperty
    @get:InputDirectory abstract val export: DirectoryProperty
    @get:OutputDirectory abstract val output: DirectoryProperty

    @TaskAction
    fun prepare() {
        val root = export.get().asFile
        val destination = output.get().asFile
        val json = JsonSlurper()
        val metadata = json.parse(root.resolve("metadata.json")) as Map<*, *>
        val version = metadata["version"] as String
        val expectedCount = (metadata["recordCount"] as Number).toInt()
        val rootKey = Regex("""^(land|air|sea)-[0-9a-f]{6}$""")
        val imagePath = Regex("""^/(dA|images)/[^\\]+\.avif$""")
        val overrides = editorial.get().asFile.readLines().filter { it.isNotBlank() }.map { line ->
            val parts = line.split('|', limit = 4)
            require(parts.size == 4) { "Expected id|model|role|description" }
            val (id, model, role, description) = parts
            require(id.matches(Regex("[0-9a-f]{32}")))
            require(model.isNotBlank() && role.isNotBlank() && description.isNotBlank())
            id to Triple(model, role, description)
        }
        require(overrides.distinctBy { it.first }.size == overrides.size)
        val overrideById = overrides.toMap()
        val photos = destination.resolve("photos")
        photos.listFiles()?.forEach { check(it.delete()) { "Could not remove ${it.name}" } }
        check(photos.isDirectory || photos.mkdirs())
        val files = root.resolve("content").listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.sortedBy { it.name }
            ?: error("Missing content directory")
        require(files.size == expectedCount) { "Expected $expectedCount records, found ${files.size}" }
        val rows = files.map { file ->
            val card = json.parse(file) as Map<*, *>
            val id = card["identifier"] as String
            val idPattern = Regex("[0-9a-f]{32}|[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")
            require(file.name == "$id.json" && id.matches(idPattern)) { "Bad id in ${file.name}: $id" }
            val domains = linkedSetOf<String>()
            (card["domain"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().forEach { item ->
                item.forEach { (key, value) ->
                    val match = rootKey.matchEntire(key as String)
                    when {
                        match != null -> domains += match.groupValues[1]
                        value == "Land" || value == "Air" || value == "Sea" -> domains += (value as String).lowercase()
                    }
                }
            }
            require(domains.size == 1) { "Expected one domain for ${card["name"]}: $domains" }
            val sections = json.parseText(card["sections"] as String) as List<*>
            val sectionMaps = sections.filterIsInstance<Map<*, *>>()
            val properties = sectionMaps.flatMap { (it["properties"] as? List<*>).orEmpty() }
                .filterIsInstance<Map<*, *>>()
            val specifications = sectionMaps.mapNotNull { specification(it) }
            val type = properties.firstNotNullOfOrNull { prop ->
                (prop["value"] as? String)?.trim()?.takeIf { prop["name"] == "Type" && it.isNotEmpty() }
            }
            val leaf = (card["domain"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
                .flatMap { it.values }.filterIsInstance<String>().asReversed()
                .firstOrNull { it != "Land" && it != "Air" && it != "Sea" }?.trim().orEmpty()
                .ifBlank { "Equipment" }
            val images = json.parseText(card["images"] as String) as List<*>
            require(images.isNotEmpty()) { "Missing photos for ${card["name"]}" }
            images.forEachIndexed { index, image ->
                val path = (image as Map<*, *>)["url"] as String
                require(imagePath.matches(path) && ".." !in path) { "Unsafe photo path $path" }
                val source = root.resolve("images$path")
                require(source.isFile) { "Missing photo $path" }
                source.copyTo(photos.resolve("$id-$index.avif"))
            }
            val editorial = overrideById[id]
            val notes = (card["notes"] as? String)?.trim().orEmpty()
            val origin = (card["originSort"] as? String)?.trim().orEmpty()
            require(origin.isNotEmpty()) { "Missing origin for ${card["name"]}" }
            CatalogRow(
                id = id,
                model = editorial?.first ?: (card["name"] as String).trim(),
                role = editorial?.second ?: (type ?: leaf),
                description = editorial?.third ?: notes.ifBlank { "${card["name"]}." },
                title = (card["name"] as String).trim(),
                domain = domains.single(),
                origin = origin,
                introduced = introducedOn(card["dateOfIntroduction"]),
                proliferation = countryList(card["proliferation"]),
                sections = specifications,
                photoCount = images.size,
                editorial = editorial != null
            )
        }
        require(overrideById.keys.all { id -> rows.any { it.id == id } }) { "Editorial entry missing from export" }
        fun collisions() = rows.groupBy { it.model }.filterValues { it.size > 1 }
        collisions().values.forEach { group ->
            group.filterNot { it.editorial }.forEach { row -> row.model = "${row.model} (${row.origin})" }
        }
        collisions().values.forEach { group ->
            group.forEach { row -> row.model = "${row.model} [${row.id.take(4)}]" }
        }
        require(rows.distinctBy { it.model }.size == rows.size)
        val domainOrder = mapOf("land" to 0, "air" to 1, "sea" to 2)
        val records = rows.sortedWith(compareBy({ domainOrder.getValue(it.domain) }, { it.model.lowercase() }, { it.id }))
        val counts = records.groupingBy { it.domain }.eachCount()
        require(counts == mapOf("land" to 2510, "air" to 1225, "sea" to 470)) { "Unexpected domains: $counts" }
        require(records.sumOf { it.photoCount } == 12188)
        require(records.sumOf { countFacts(it.sections) } > 100_000) { "Specification sections were not exported" }
        require(records.any { row -> sectionTitles(row.sections).any { it == "Fire Control" } })
        require(records.any { row -> sectionTitles(row.sections).any { it == "Protection" } })
        require(records.any { row -> sectionTitles(row.sections).any { it == "Communications" } })
        destination.resolve("catalog.json").writeText(
            JsonOutput.toJson(mapOf(
                "version" to version,
                "records" to records.map { row ->
                    mapOf(
                        "id" to row.id, "model" to row.model, "role" to row.role,
                        "description" to row.description, "title" to row.title, "domain" to row.domain,
                        "origin" to row.origin, "introduced" to row.introduced,
                        "proliferation" to row.proliferation, "sections" to row.sections,
                        "photoCount" to row.photoCount
                    )
                }
            )),
            Charsets.UTF_8
        )
        logger.lifecycle("Prepared ${records.size} equipment records and ${records.sumOf { it.photoCount }} photos")
    }

    private fun specification(section: Map<*, *>): Map<String, Any>? {
        val title = (section["name"] as? String)?.trim().orEmpty().ifBlank { "Details" }
        val facts = (section["properties"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().mapNotNull { prop ->
            val raw = (prop["value"] as? String)?.trim().orEmpty()
            if (raw.isEmpty()) return@mapNotNull null
            val units = (prop["units"] as? String)?.trim().orEmpty()
            val numeric = raw.matches(Regex("""[+-]?\d[\d,.]*(?:\s*-\s*[+-]?\d[\d,.]*)?"""))
            val value = if (units.isNotEmpty() && numeric && !raw.endsWith(units, ignoreCase = true)) {
                "$raw $units"
            } else {
                raw
            }
            mapOf("label" to (prop["name"] as? String)?.trim().orEmpty().ifBlank { "Notes" }, "value" to value)
        }
        val children = (section["sections"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().mapNotNull { specification(it) }
        if (facts.isEmpty() && children.isEmpty()) return null
        return mapOf("title" to title, "facts" to facts, "sections" to children)
    }

    private fun introducedOn(value: Any?): String {
        val text = (value as? String)?.trim().orEmpty()
        return if (text.length >= 10 && text[4] == '-' && text[7] == '-') text.take(10) else ""
    }

    private fun countryList(value: Any?): String = (value as? List<*>).orEmpty().flatMap { item ->
        when (item) {
            is Map<*, *> -> item.values.filterIsInstance<String>()
            is String -> listOf(item)
            else -> emptyList()
        }
    }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")

    private fun sectionTitles(sections: List<Map<String, Any>>): Sequence<String> = sections.asSequence().flatMap { section ->
        sequenceOf(section["title"] as String) + sectionTitles(childSections(section))
    }

    private fun countFacts(sections: List<Map<String, Any>>): Int = sections.sumOf { section ->
        (section["facts"] as List<*>).size + countFacts(childSections(section))
    }

    private fun childSections(section: Map<String, Any>): List<Map<String, Any>> =
        (section["sections"] as? List<*>).orEmpty().filterIsInstance<Map<String, Any>>()
}

private data class CatalogRow(
    val id: String,
    var model: String,
    val role: String,
    val description: String,
    val title: String,
    val domain: String,
    val origin: String,
    val introduced: String,
    val proliferation: String,
    val sections: List<Map<String, Any>>,
    val photoCount: Int,
    val editorial: Boolean
)

val prepareCatalog = tasks.register<PrepareCatalog>("prepareCatalog") {
    description = "Prepare the catalog for the application"
    group = "Precompilation"
    editorial.set(layout.projectDirectory.file("support-catalog.txt"))
    export.set(rootProject.layout.projectDirectory.dir("WEG_Data_20261216-191458Z"))
}

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(prepareCatalog, PrepareCatalog::output)
}

dependencies {
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    @Suppress("AvoidDuplicateDependencies")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    @Suppress("AvoidDuplicateDependencies")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}