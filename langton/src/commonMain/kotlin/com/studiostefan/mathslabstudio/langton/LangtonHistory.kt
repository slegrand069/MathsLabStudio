package com.studiostefan.mathslabstudio.langton

data class HistoryPoint(val iteration: Long, val active: Int, val visited: Int)

internal class LangtonHistory {
    val points = ArrayList<HistoryPoint>()
    var interval = 1L
        private set

    fun record(iteration: Long, active: Int, visited: Int) {
        if (iteration % interval != 0L) return
        val point = HistoryPoint(iteration, active, visited)
        if (points.lastOrNull()?.iteration == iteration) {
            points[points.lastIndex] = point
            return
        }
        if (points.size == CAPACITY) {
            interval *= 2
            var writeIndex = 0
            for (old in points) {
                if (old.iteration % interval == 0L) points[writeIndex++] = old
            }
            points.subList(writeIndex, points.size).clear()
        }
        if (iteration % interval == 0L) points.add(point)
    }

    fun restore(interval: Long, points: List<HistoryPoint>) {
        require(interval > 0 && interval.countOneBits() == 1 && points.size in 1..CAPACITY)
        require(points.first().iteration == 0L && points.zipWithNext().all { (a, b) -> a.iteration < b.iteration })
        require(points.all { it.iteration % interval == 0L && it.active >= 0 && it.visited >= 1 })
        this.interval = interval
        this.points.clear()
        this.points.addAll(points)
    }

    companion object { const val CAPACITY = 1024 }
}
