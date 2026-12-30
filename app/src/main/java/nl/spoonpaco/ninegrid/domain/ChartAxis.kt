package nl.spoonpaco.ninegrid.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Assen van de grafiek met ronde stappen (Mick 30 dec): hulplijnen op 1, 2, 5, 10, 20, 50 … in plaats van
 * willekeurige bedragen. De stap past zich vanzelf aan als de waarden snel stijgen of dalen.
 */
object ChartAxis {
    /** Een as: onderkant, bovenkant, stap tussen twee hulplijnen; [ticks] zijn de waarden van de hulplijnen. */
    data class Axis(val min: Double, val max: Double, val step: Double) {
        val ticks: List<Double> get() {
            val n = ((max - min) / step).let { kotlin.math.round(it).toInt() }.coerceIn(1, 12)
            return (0..n).map { min + it * step }
        }
        val intervals: Int get() = ticks.size - 1
    }

    /** De kleinste ronde stap (1, 2, 2,5 of 5 maal een macht van 10) die minstens [raw] is. */
    fun niceStep(raw: Double, wholeOnly: Boolean = false): Double {
        if (raw <= 0.0 || raw.isNaN()) return 1.0
        val mag = 10.0.pow(floor(log10(raw)))
        val steps = if (wholeOnly && mag < 10) listOf(1.0, 2.0, 5.0, 10.0) else listOf(1.0, 2.0, 2.5, 5.0, 10.0)
        val step = steps.map { it * mag }.first { it >= raw * (1 - 1e-9) }
        return if (wholeOnly) maxOf(1.0, kotlin.math.round(step)) else step
    }

    /**
     * Ronde as rond [values], met ongeveer [target] vakken (3 tot 5 hulplijnen). Niet onder nul als alle waarden
     * nul of meer zijn. [wholeOnly]: alleen hele getallen (aantal kaarten, hele euro's bij grote bedragen).
     */
    fun fit(values: List<Double>, target: Int = 4, wholeOnly: Boolean = false): Axis {
        if (values.isEmpty()) return Axis(0.0, 1.0, if (wholeOnly) 1.0 else 0.25)
        var lo = values.min(); var hi = values.max()
        if (hi - lo < 1e-9) {
            // Alles gelijk: een band eromheen, zodat de lijn in het midden loopt.
            val pad = maxOf(abs(hi) * 0.02, if (wholeOnly) 2.0 else 1.0)
            lo -= pad; hi += pad
        }
        var step = niceStep((hi - lo) / target, wholeOnly)
        var min = floor(lo / step) * step
        var max = ceil(hi / step) * step
        // Te veel hulplijnen (afronding aan beide kanten): een stap groter.
        while ((max - min) / step > target + 1.5) {
            step = niceStep(step * 1.01, wholeOnly)
            min = floor(lo / step) * step; max = ceil(hi / step) * step
        }
        if (values.min() >= 0 && min < 0) min = 0.0
        if (max - min < step) max = min + step
        return Axis(min, max, step)
    }

    /** Een tweede as (rechts) met hetzelfde aantal vakken als [intervals], zodat de hulplijnen samenvallen. */
    fun aligned(values: List<Double>, intervals: Int, wholeOnly: Boolean = false): Axis {
        if (values.isEmpty() || intervals < 1) return fit(values, maxOf(intervals, 1), wholeOnly)
        val lo = values.min(); val hi = values.max().let { if (it - lo < 1e-9) it + 1 else it }
        var step = niceStep((hi - lo) / intervals, wholeOnly)
        repeat(8) {
            val min = floor(lo / step) * step
            if (min + intervals * step >= hi - 1e-9) return Axis(if (lo >= 0 && min < 0) 0.0 else min, (if (lo >= 0 && min < 0) 0.0 else min) + intervals * step, step)
            step = niceStep(step * 1.01, wholeOnly)
        }
        val min = floor(lo / step) * step
        return Axis(min, min + intervals * step, step)
    }

    /**
     * Prijsbeweging doorlopend (Mick 30 dec): de lijn wordt vanaf de allereerste dag uitgerekend, de periode bepaalt
     * alleen welk stuk je ziet. [days]: per dag (op volgorde) de waarde aan het eind van de dag en de koerswinst van die
     * dag (null = onbekend). In euro: de koerswinst opgeteld; in procenten: geketend als een beurskoers
     * (winst / waarde van de dag ervoor). De eerste bekende dag begint op 0.
     */
    fun gainLine(days: List<Triple<Long, Double, Double?>>, percent: Boolean): List<Pair<Long, Double>> {
        val out = mutableListOf<Pair<Long, Double>>()
        var sum = 0.0; var index = 1.0
        var prevValue: Double? = null; var prevT = 0L
        for ((t, value, gain) in days) {
            if (gain != null) {
                if (percent) {
                    val base = prevValue
                    if (base != null && base > 0.0) index *= 1.0 + gain / base
                } else sum += gain
                // Beginpunt op de dag ervoor, zodat de beweging van de eerste dag meetelt.
                if (out.isEmpty() && prevValue != null) out += prevT to 0.0
                out += t to (if (percent) (index - 1.0) * 100.0 else sum)
            }
            prevValue = value; prevT = t
        }
        return out
    }

    /**
     * Het stuk van een doorlopende lijn vanaf [from]: de laatste meting vóór [from] komt op [from] te staan, zodat
     * de lijn links niet bij een willekeurige dag begint maar doorloopt.
     */
    fun window(points: List<Pair<Long, Double>>, from: Long): List<Pair<Long, Double>> {
        val inside = points.filter { it.first >= from }
        val before = points.lastOrNull { it.first < from } ?: return inside
        return if (inside.firstOrNull()?.first == from) inside else listOf(from to before.second) + inside
    }

    /** Wat de periode deed: verschil tussen het eerste en laatste punt, en het percentage als dat zin heeft. */
    fun change(points: List<Pair<Long, Double>>): Pair<Double, Double?>? {
        if (points.size < 2) return null
        val a = points.first().second; val b = points.last().second
        return (b - a) to (if (a > 0.0) (b / a - 1.0) * 100.0 else null)
    }
}
