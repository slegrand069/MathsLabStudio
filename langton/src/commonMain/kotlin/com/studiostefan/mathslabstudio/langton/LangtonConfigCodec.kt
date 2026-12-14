package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object LangtonConfigCodec {
    const val FORMAT = "MathsLabStudio.LangtonConfig"
    const val VERSION = "1.0"
    const val MAX_BYTES = 6 * 1024 * 1024
    const val MAX_CONFIGURATIONS = 500
    const val MAX_CELLS = 65_536
    const val MAX_TOTAL_CELLS = 100_000
    const val MAX_NAME = 100
    const val MAX_DESCRIPTION = 1_000

    fun decode(text: String): List<LangtonConfiguration> {
        val root = parse(text)
        root.checkFields("format", "version", "configurations")
        require(root.string("format") == FORMAT) { "Ce fichier ne contient pas de configurations Langton." }
        require(root.string("version") == VERSION) { "Version de configuration Langton non prise en charge." }
        return readEntries(root, false).map { it.configuration }
    }

    fun encode(configurations: List<LangtonConfiguration>): String {
        require(configurations.isNotEmpty()) { "Aucune configuration personnelle à exporter." }
        return encodeEntries(configurations.map { SavedConfiguration(it) }, false)
    }

    fun decodeLibrary(text: String): List<SavedConfiguration> {
        val root = parse(text)
        root.checkFields("format", "version", "configurations")
        require(root.string("format") == LIBRARY_FORMAT && root.string("version") == VERSION) {
            "Bibliothèque Langton incompatible."
        }
        val entries = readEntries(root, true)
        require(entries.distinctBy { it.configuration.name.lowercase() }.size == entries.size)
        return entries
    }

    fun encodeLibrary(entries: List<SavedConfiguration>): String = encodeEntries(entries, true)

    fun validateConfiguration(configuration: LangtonConfiguration) {
        require(configuration.name.length <= MAX_NAME) { "Le nom est limité à $MAX_NAME caractères." }
        require(configuration.description.length <= MAX_DESCRIPTION) {
            "La description est limitée à $MAX_DESCRIPTION caractères."
        }
        require(configuration.cells.size <= MAX_CELLS) { "Une configuration est limitée à $MAX_CELLS cases actives." }
    }

    private fun parse(text: String): JsonObject {
        require(text.encodeToByteArray().size <= MAX_BYTES) { "Le fichier est limité à 6 Mio." }
        try {
            return Json.parseToJsonElement(text.removePrefix("\uFEFF")) as? JsonObject
                ?: throw IllegalArgumentException("Un objet JSON est attendu à la racine.")
        } catch (_: SerializationException) {
            throw IllegalArgumentException("Fichier JSON malformé.")
        }
    }

    private fun readEntries(root: JsonObject, library: Boolean): List<SavedConfiguration> {
        val list = root.array("configurations")
        require(list.size in (if (library) 0 else 1)..MAX_CONFIGURATIONS) {
            "Le fichier doit contenir de 1 à $MAX_CONFIGURATIONS configurations."
        }
        var remaining = MAX_TOTAL_CELLS
        return list.mapIndexed { index, item ->
            try {
                val configuration = item as? JsonObject ?: errorAt("Un objet est attendu.")
                if (library) configuration.checkFields("name", "description", "cells", "ants", "favorite")
                else configuration.checkFields("name", "description", "cells", "ants")
                val name = configuration.string("name").trim()
                val description = if ("description" in configuration) configuration.string("description") else ""
                val cellArray = configuration.array("cells")
                require(cellArray.size <= MAX_CELLS && cellArray.size <= remaining) {
                    "Le nombre de cases actives dépasse la capacité du fichier."
                }
                remaining -= cellArray.size
                val cells = cellArray.mapTo(LinkedHashSet()) {
                    val cell = it as? JsonObject ?: errorAt("Case invalide.")
                    cell.checkFields("x", "y")
                    cell.coordinates()
                }
                require(cells.size == cellArray.size) { "Une case active apparaît plusieurs fois." }
                val ants = configuration.array("ants")
                require(ants.size in 1..MAX_MICE) { "De 1 à 10 souris sont attendues." }
                val mice = ants.map {
                    val ant = it as? JsonObject ?: errorAt("Souris invalide.")
                    ant.checkFields("x", "y", "direction", "color")
                    val direction = Direction.entries.firstOrNull { it.name == ant.string("direction") }
                        ?: errorAt("Orientation invalide (N, E, S ou W attendue).")
                    val color = MouseColor.fromStoredId(ant.string("color"))
                    MouseStart(ant.coordinates(), direction, color)
                }
                val model = LangtonConfiguration(name, description, cells, mice)
                validateConfiguration(model)
                val favorite = if (library) {
                    (configuration["favorite"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
                        ?: errorAt("Indicateur favori invalide.")
                } else false
                SavedConfiguration(model, favorite)
            } catch (error: IllegalArgumentException) {
                throw IllegalArgumentException("Configuration ${index + 1} — ${error.message}")
            }
        }
    }

    private fun encodeEntries(entries: List<SavedConfiguration>, library: Boolean): String {
        require(entries.size <= MAX_CONFIGURATIONS && entries.sumOf { it.configuration.cells.size.toLong() } <= MAX_TOTAL_CELLS) {
            "Capacité de la bibliothèque atteinte ($MAX_CONFIGURATIONS configurations, $MAX_TOTAL_CELLS cases au total)."
        }
        val root = buildJsonObject {
            put("format", if (library) LIBRARY_FORMAT else FORMAT)
            put("version", VERSION)
            put("configurations", JsonArray(entries.map { saved ->
                val configuration = saved.configuration
                validateConfiguration(configuration)
                buildJsonObject {
                    put("name", configuration.name)
                    if (configuration.description.isNotEmpty()) put("description", configuration.description)
                    put("cells", JsonArray(configuration.cells.map { cell ->
                        buildJsonObject { put("x", x(cell)); put("y", y(cell)) }
                    }))
                    put("ants", JsonArray(configuration.mice.map { mouse ->
                        buildJsonObject {
                            put("x", x(mouse.cell))
                            put("y", y(mouse.cell))
                            put("direction", mouse.direction.name)
                            put("color", mouse.color.name)
                        }
                    }))
                    if (library) put("favorite", saved.favorite)
                }
            }))
        }
        return root.toString().also {
            require(it.encodeToByteArray().size <= MAX_BYTES) { "Capacité du fichier de configurations atteinte (6 Mio)." }
        }
    }

    private fun JsonObject.checkFields(vararg allowed: String) {
        val unexpected = keys.firstOrNull { it !in allowed }
        require(unexpected == null) { "Champ inconnu « $unexpected »." }
    }

    private fun JsonObject.string(key: String) =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: errorAt("« $key » doit être une chaîne.")

    private fun JsonObject.array(key: String) =
        get(key) as? JsonArray ?: errorAt("« $key » doit être un tableau.")

    private fun JsonObject.coordinates() = pack(coordinate("x"), coordinate("y"))

    private fun JsonObject.coordinate(key: String): Int =
        (get(key) as? JsonPrimitive)?.takeIf { !it.isString && INTEGER.matches(it.content) }?.intOrNull
            ?: errorAt("« $key » doit être un entier signé sur 32 bits.")

    private fun errorAt(message: String): Nothing = throw IllegalArgumentException(message)

    private const val LIBRARY_FORMAT = "MathsLabStudio.LangtonLibrary"
    private val INTEGER = Regex("-?(0|[1-9][0-9]*)")
}

data class SavedConfiguration(val configuration: LangtonConfiguration, val favorite: Boolean = false)

/** Mutations build a replacement library. The caller publishes it only after the atomic write. */
class LangtonLibrary(val entries: List<SavedConfiguration> = emptyList()) {
    fun import(text: String): LangtonLibrary = addAll(LangtonConfigCodec.decode(text))

    fun add(configuration: LangtonConfiguration): LangtonLibrary = addAll(listOf(configuration))

    fun rename(name: String, newName: String): LangtonLibrary {
        val current = find(name)
        val available = entries.filter { it !== current }
        val candidate = current.configuration.copy(name = newName.trim())
        LangtonConfigCodec.validateConfiguration(candidate)
        val unique = uniqueName(candidate.name, available.mapTo(HashSet()) { it.configuration.name.lowercase() })
        return LangtonLibrary(entries.map { if (it === current) current.copy(configuration = candidate.copy(name = unique)) else it })
    }

    fun duplicate(name: String): LangtonLibrary = add(find(name).configuration)

    fun toggleFavorite(name: String): LangtonLibrary {
        val current = find(name)
        return LangtonLibrary(entries.map { if (it === current) current.copy(favorite = !current.favorite) else it })
    }

    fun delete(name: String): LangtonLibrary {
        val current = find(name)
        return LangtonLibrary(entries.filter { it !== current })
    }

    fun find(name: String): SavedConfiguration =
        requireNotNull(entries.firstOrNull { it.configuration.name == name }) { "Configuration introuvable." }

    fun export(): String = LangtonConfigCodec.encode(entries.map { it.configuration })

    private fun addAll(configurations: List<LangtonConfiguration>): LangtonLibrary {
        val used = entries.mapTo(HashSet()) { it.configuration.name.lowercase() }
        val added = configurations.map {
            val configuration = it.copy(name = it.name.trim())
            LangtonConfigCodec.validateConfiguration(configuration)
            SavedConfiguration(configuration.copy(name = uniqueName(configuration.name, used)))
        }
        return LangtonLibrary(entries + added)
    }

    private fun uniqueName(name: String, used: MutableSet<String>): String {
        if (used.add(name.lowercase())) return name
        var number = 2
        while (true) {
            val suffix = " ($number)"
            val candidate = name.take(LangtonConfigCodec.MAX_NAME - suffix.length).trimEnd() + suffix
            if (used.add(candidate.lowercase())) return candidate
            number++
        }
    }
}
