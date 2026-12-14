package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LangtonConfigCodecTest {
    @Test
    fun importsAnExternalFileWithSeveralConfigurationsAndRoundTrips() {
        val external = """
            {
              "format": "MathsLabStudio.LangtonConfig", "version": "1.0",
              "configurations": [
                {"name":" Première ", "cells":[{"x":-2147483648,"y":2147483647}],
                 "ants":[{"x":-3,"y":2,"direction":"E","color":"RED"},
                         {"x":-3,"y":2,"direction":"W","color":"BLUE_DARK"}]},
                {"name":"Deuxième","description":"Une description", "cells":[],
                 "ants":[{"x":0,"y":0,"direction":"N","color":"BLACK"}]}
              ]
            }
        """.trimIndent()
        val library = LangtonLibrary().import(external)
        val (first, second) = library.entries.map { it.configuration }
        assertEquals("Première", first.name)
        assertEquals("", first.description)
        assertEquals("Une description", second.description)
        assertEquals(setOf(pack(Int.MIN_VALUE, Int.MAX_VALUE)), first.cells)
        assertEquals(listOf(MouseColor.RED, MouseColor.BLUE_DARK), first.mice.map { it.color })
        assertEquals(first.mice[0].cell, first.mice[1].cell)
        assertTrue(first.cells.all { LangtonEngine(first).ownerAt(it) == NO_AUTHOR })
        assertEquals(library.entries, LangtonLibrary().import(library.export()).entries)
    }

    @Test
    fun libraryMutationsPreserveFavoritesAndUseCollisionFreeNames() {
        val original = LangtonPresets.classic.copy(name = "Duel")
        val duplicate = original.copy(description = "importée")
        val first = LangtonLibrary().add(original).toggleFavorite("Duel")
        val imported = first.import(LangtonConfigCodec.encode(listOf(duplicate, duplicate.copy(name = "duel"))))
        assertEquals(listOf("Duel", "Duel (2)", "duel (3)"), imported.entries.map { it.configuration.name })
        assertEquals(original, imported.find("Duel").configuration)
        val updated = imported.rename("Duel (2)", "Autre").duplicate("Duel").delete("duel (3)")
        assertEquals(listOf("Duel", "Autre", "Duel (2)"), updated.entries.map { it.configuration.name })
        assertTrue(updated.find("Duel").favorite)
        assertFalse(updated.find("Duel (2)").favorite)
        assertEquals(updated.entries, LangtonConfigCodec.decodeLibrary(LangtonConfigCodec.encodeLibrary(updated.entries)))
        assertFalse(updated.export().contains("favorite"))
    }

    @Test
    fun legacyColorsMigrateInPlaceInJsonAndPersonalLibrary() {
        val oldNames = listOf("BLACK", "PINK", "RED", "YELLOW", "ORANGE", "GREEN", "BLUE_LIGHT", "BLUE_DARK", "PURPLE", "BROWN")
        val oldMice = oldNames.mapIndexed { x, color ->
            """{"x":$x,"y":0,"direction":"N","color":"$color"}"""
        }.joinToString(",")
        val configuration = """{"name":"Colonie","cells":[],"ants":[$oldMice]}"""
        val imported = LangtonLibrary().import(document(configuration))
        val expected = listOf(MouseColor.BLACK, MouseColor.GREEN_LIGHT, MouseColor.RED, MouseColor.YELLOW,
            MouseColor.ORANGE, MouseColor.GREEN_DARK, MouseColor.BLUE_LIGHT, MouseColor.BLUE_DARK,
            MouseColor.PURPLE, MouseColor.BROWN)
        val mice = imported.find("Colonie").configuration.mice
        assertEquals(expected, mice.map { it.color })
        assertEquals((0..9).map { pack(it, 0) }, mice.map { it.cell })

        val legacyLibrary = document(configuration.dropLast(1) + ""","favorite":true}""")
            .replace("MathsLabStudio.LangtonConfig", "MathsLabStudio.LangtonLibrary")
        val favorites = LangtonConfigCodec.decodeLibrary(legacyLibrary)
        assertEquals(listOf(SavedConfiguration(imported.find("Colonie").configuration, favorite = true)), favorites)
        assertEquals(favorites, LangtonConfigCodec.decodeLibrary(LangtonConfigCodec.encodeLibrary(favorites)))

        val export = imported.export()
        assertFalse(export.contains("\"PINK\""))
        assertFalse(export.contains("\"GREEN\""))
        assertTrue(export.contains("\"GREEN_LIGHT\""))
        assertTrue(export.contains("\"GREEN_DARK\""))
        assertEquals(imported.entries, LangtonLibrary().import(export).entries)
    }

    @Test
    fun mixedAliasesThatResolveToTheSameActiveColorRejectTheWholeFile() {
        val valid = """{"name":"Valide","cells":[],"ants":[{"x":0,"y":0,"direction":"N","color":"RED"}]}"""
        for ((old, current) in listOf("PINK" to "GREEN_LIGHT", "GREEN" to "GREEN_DARK")) {
            val invalid = """{"name":"Doublon","cells":[],"ants":[
                {"x":0,"y":0,"direction":"N","color":"$old"},
                {"x":1,"y":0,"direction":"N","color":"$current"}
            ]}"""
            val failure = assertFailsWith<IllegalArgumentException> { LangtonLibrary().import(document("$valid,$invalid")) }
            assertTrue(failure.message.orEmpty().contains("Configuration 2"))
        }
    }

    @Test
    fun invalidContentRejectsTheEntireImport() {
        val ant = """{"x":0,"y":0,"direction":"N","color":"BLACK"}"""
        val valid = """{"name":"Avant","cells":[],"ants":[$ant]}"""
        val invalid = listOf(
            """{"name":"Après","cells":[],"ants":[]}""",
            """{"name":"Après","cells":[],"ants":[${List(11) { ant }.joinToString(",")}]}""",
            valid.replace("BLACK", "WHITE"),
            valid.replace("\"N\"", "\"NE\""),
            valid.replace("\"x\":0", "\"x\":\"0\""),
            valid.replace("\"x\":0", "\"x\":1.0"),
            valid.replace("\"y\":0", "\"y\":-2147483649"),
            valid.replace("Avant", "  "),
            valid.replace("[]", """[{"x":1,"y":0},{"x":1,"y":0}]"""),
            valid.replace("[$ant]", "[$ant,$ant]"),
        )
        val library = LangtonLibrary().add(LangtonPresets.classic)
        for (entry in invalid) {
            val text = document("$valid,$entry")
            val error = assertFailsWith<IllegalArgumentException> { library.import(text) }
            assertTrue(error.message.orEmpty().contains("Configuration 2"), error.message)
            assertEquals(listOf(LangtonPresets.classic), library.entries.map { it.configuration })
        }
        assertFailsWith<IllegalArgumentException> { library.import(document(valid).dropLast(2)) }
        assertFailsWith<IllegalArgumentException> { library.import(document(valid, "2.0")) }
        assertFailsWith<IllegalArgumentException> { library.import(document("").replace("LangtonConfig", "OtherFormat")) }
        assertFailsWith<IllegalArgumentException> { library.import(document("")) }
    }

    private fun document(entries: String, version: String = "1.0") =
        """{"format":"MathsLabStudio.LangtonConfig","version":"$version","configurations":[$entries]}"""
}
