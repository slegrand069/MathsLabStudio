package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.demo.PopulationSplitMix64V1
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack

enum class Direction(val dx: Int, val dy: Int, val label: String) {
    N(0, -1, "↑"), E(1, 0, "→"), S(0, 1, "↓"), W(-1, 0, "←");

    fun turn(right: Boolean): Direction = entries[(ordinal + if (right) 1 else 3) % 4]
}

enum class MouseColor(val argb: Long, val label: String) {
    BLACK(0xFF000000, "Noir"),
    RED(0xFFEF4444, "Rouge"),
    BLUE_DARK(0xFF1D4ED8, "Bleu foncé"),
    GREEN_DARK(0xFF15803D, "Vert foncé"),
    YELLOW(0xFFEAB308, "Jaune"),
    PURPLE(0xFF9333EA, "Violet"),
    ORANGE(0xFFF97316, "Orange"),
    BLUE_LIGHT(0xFF38BDF8, "Bleu clair"),
    BROWN(0xFF795548, "Marron"),
    GREEN_LIGHT(0xFF84CC16, "Vert clair");

    companion object {
        /** The old palette maps one-to-one onto the current palette. Writers use enum names. */
        internal fun fromStoredId(id: String): MouseColor = when (id) {
            "PINK" -> GREEN_LIGHT
            "GREEN" -> GREEN_DARK
            else -> entries.firstOrNull { it.name == id }
                ?: throw IllegalArgumentException("Identifiant de couleur invalide.")
        }
    }
}

const val MAX_MICE = 10

data class MouseStart(val cell: Long, val direction: Direction, val color: MouseColor)

data class LangtonConfiguration(
    val name: String,
    val description: String = "",
    val cells: Set<Long> = emptySet(),
    val mice: List<MouseStart>,
) {
    init {
        require(name.isNotBlank()) { "Le nom est obligatoire." }
        require(mice.size in 1..MAX_MICE) { "Une configuration doit contenir de 1 à 10 souris." }
        require(mice.map { it.color }.distinct().size == mice.size) {
            "Les souris d’une configuration doivent avoir des couleurs distinctes."
        }
    }
}

object LangtonPresets {
    private fun configuration(
        name: String,
        vararg mice: Triple<Int, Int, Direction>,
        cells: Set<Long> = emptySet(),
    ) = LangtonConfiguration(name, cells = cells, mice = mice.mapIndexed { i, (x, y, direction) ->
        MouseStart(pack(x, y), direction, MouseColor.entries[i])
    })

    private fun zone(radius: Int, include: (Int, Int) -> Boolean): Set<Long> = buildSet {
        for (y in -radius..radius) for (x in -radius..radius) if (include(x, y)) add(pack(x, y))
    }

    val classic = configuration("Langton classique", Triple(0, 0, Direction.N))
    val all = listOf(
        classic,
        configuration("Duel face à face", Triple(-4, 0, Direction.E), Triple(4, 0, Direction.W)),
        configuration("Dos à dos", Triple(-2, 0, Direction.W), Triple(2, 0, Direction.E)),
        configuration("Poursuite", Triple(-4, 0, Direction.E), Triple(0, 0, Direction.E)),
        configuration("Quatuor symétrique", Triple(-4, -4, Direction.E), Triple(4, -4, Direction.S),
            Triple(4, 4, Direction.W), Triple(-4, 4, Direction.N)),
        configuration("Ronde", Triple(0, -5, Direction.E), Triple(5, 0, Direction.S),
            Triple(0, 5, Direction.W), Triple(-5, 0, Direction.N)),
        configuration("Colonie de dix souris", *Array(10) { i ->
            Triple((i % 5 - 2) * 4, (i / 5 * 2 - 1) * 3, Direction.entries[i % 4])
        }),
        configuration("Damier", Triple(0, 0, Direction.N), cells = zone(8) { x, y -> (x + y) % 2 == 0 }),
        configuration("Îlot noir", Triple(-5, 0, Direction.E), Triple(5, 0, Direction.W),
            cells = zone(3) { _, _ -> true }),
        random(25, 25, 36, 7109L, 4).copy(name = "Chaos initial"),
    )

    fun random(width: Int, height: Int, density: Int, seed: Long, mouseCount: Int): LangtonConfiguration {
        require(width in 1..256 && height in 1..256 && density in 0..100 && mouseCount in 1..MAX_MICE) {
            "Vérifiez les dimensions (1–256), la densité (0–100 %) et le nombre de souris (1–10)."
        }
        val random = PopulationSplitMix64V1(seed)
        val cells = buildSet {
            for (y in 0 until height) for (x in 0 until width) {
                if (random.nextDouble() * 100 < density) add(pack(x - width / 2, y - height / 2))
            }
        }
        val mice = List(mouseCount) { index ->
            val x = (random.nextDouble() * width).toInt() - width / 2
            val y = (random.nextDouble() * height).toInt() - height / 2
            val direction = Direction.entries[(random.nextDouble() * 4).toInt()]
            MouseStart(pack(x, y), direction, MouseColor.entries[index])
        }
        return LangtonConfiguration("Aléatoire", cells = cells, mice = mice)
    }
}
