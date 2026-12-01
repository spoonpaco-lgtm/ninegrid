package nl.spoonpaco.ninegrid.domain

/**
 * De printkiezer (0.9.17): de naam is gelezen, nu welke print. Alle prints met die naam (uit de offline database)
 * krijgen punten voor wat er in de voetregel staat: nummer, setcode, zeldzaamheidsletter en jaartal.
 *
 * De voetregel wordt vaak half goed gelezen ("S0130" voor 139, "FON" of "FDNN" voor FDN). Een kleine afwijking
 * telt dus mee, maar alleen tussen prints die echt bestaan met die naam: er komt nooit een verzonnen nummer uit.
 * Groen (zeker) alleen als set en nummer duidelijk kloppen; anders is het een keuze die gecontroleerd moet worden.
 */
object PrintPick {
    /** Herdrukreeksen met de setcode van het origineel op de kaart (The List): nooit de standaardkeuze. */
    val LIST_SETS = setOf("plst", "ulst")

    /** [total]: het hoogste gewone nummer in de set (bij oude sets het aantal kaarten, de "249" van "10/249"). */
    data class Cand(val id: String, val set: String, val number: String, val rarity: String = "", val year: String = "", val basicLand: Boolean = false, val total: Int? = null)
    /**
     * [numbers]: met zeldzaamheidsletter of /totaal (telt ook op één teken na); [loose]: een los getal (alleen precies);
     * [llc]: wat er achter "LLC" in de copyrightregel van oude kaarten staat ("10/249", vaak zonder / gelezen: "81249").
     */
    data class Footer(val numbers: Set<String>, val sets: Set<String>, val rarity: Char?, val year: String?, val loose: Set<String> = emptySet(), val llc: Set<String> = emptySet())
    /** [numberExact]: het nummer van de gekozen print stond precies in de voetregel. */
    data class Pick(val cand: Cand, val sure: Boolean, val score: Double, val why: String, val numberExact: Boolean = false)

    private const val LANGS = "EN|DE|FR|IT|ES|PT|JA|JP|KO|RU|ZH|CS|CT|PH"
    // "C 0139", "CO098", "C O16S", "U0146", "R O122": zeldzaamheidsletter met 3 of 4 tekens die cijfers moeten zijn.
    private val letterNumber = Regex("""(?<![A-Z0-9])([CURMSLTP])\s?([0-9OILS]{3,4})(?![0-9A-Z])""")
    // "229/254 M"
    private val slashNumber = Regex("""(?<![A-Z0-9])([0-9OIL]{1,4})\s*/\s*[0-9OIL]{2,4}""")
    // Een regel die alleen een nummer is ("0233", "248").
    private val loneNumber = Regex("""^\s*([0-9OILS]{3,4})\s*[CURMSLTP]?\s*$""")
    // Setcode met taal, ook aan elkaar ("FDNEN", "FDN•ENDIMITAR", "FONNEN").
    private val setLang = Regex("""(?<![A-Z0-9])([A-Z0-9]{2,5}?)\s*[•·*.\-+°,★☆✩✭]?\s*(?:$LANGS)""")
    private val year = Regex("""(?<![0-9])(20[0-3][0-9])(?![0-9])""")
    // Oude kaarten (tot ongeveer 2014): het nummer staat achter de copyright, "…Wizards of the Coast LLC 10/249".
    private val llcNumber = Regex("""L{2,3}C\s*([0-9OILS/ ]{3,10})""")

    /** Zet een gelezen nummer om naar cijfers: O → 0, I/L → 1, S → 5; voorloopnullen weg. Null zonder echt cijfer. */
    fun digits(raw: String): String? {
        if (raw.none { it.isDigit() }) return null
        return raw.uppercase().map { when (it) { 'O' -> '0'; 'I', 'L' -> '1'; 'S' -> '5'; else -> it } }
            .joinToString("").trimStart('0').ifEmpty { "0" }.takeIf { d -> d.all { it.isDigit() } }
    }

    fun isYear(d: String) = d.length == 4 && d.toIntOrNull()?.let { it in 2000..2039 } == true

    fun footer(lines: List<String>): Footer {
        val numbers = linkedSetOf<String>(); val sets = linkedSetOf<String>(); val loose = linkedSetOf<String>(); val llc = linkedSetOf<String>()
        var rarity: Char? = null; var yr: String? = null
        for (raw in lines) {
            val r = raw.replace(Regex("""\s+"""), " ")
            val t = r.uppercase()
            // De copyrightregel ("© 2024 Wizards", "C 2024 W'izards"): het jaartal; een jaartal is nooit een nummer (isYear).
            val copyright = t.contains("WIZARD") || t.contains("COAST") || t.contains("©") || t.contains("&")
            if (copyright && yr == null) year.find(t)?.let { yr = it.groupValues[1] }
            llcNumber.find(t)?.let { m ->
                val v = m.groupValues[1].filter { it != ' ' }.map { when (it) { 'O' -> '0'; 'I', 'L' -> '1'; 'S' -> '5'; else -> it } }.joinToString("")
                if (v.count { it.isDigit() } >= 3) llc += v
            }
            for (m in letterNumber.findAll(t)) {
                val d = digits(m.groupValues[2]) ?: continue
                if (isYear(d)) continue
                numbers += d; if (rarity == null) rarity = m.groupValues[1][0]
            }
            slashNumber.findAll(t).forEach { m -> digits(m.groupValues[1])?.let { numbers += it } }
            // Een los getal kan ook iets anders zijn ("200" van de manakosten, testset 23 nov: Bake into a Pie → JMP 201).
            loneNumber.matchEntire(t)?.let { m -> digits(m.groupValues[1])?.takeUnless(::isYear)?.let { loose += it } }
            // Op de regel zoals gelezen (niet in hoofdletters): de voetregel is in hoofdletters, regeltekst niet
            // ("Create a Food token" mag geen setcode "TOK" opleveren).
            for (m in setLang.findAll(r)) {
                val code = m.groupValues[1]
                if (code.length >= 3 && code.any { it.isLetter() }) sets += if (code.first() == '0') "O" + code.drop(1) else code
            }
        }
        return Footer(numbers, sets, rarity, yr, loose - numbers, llc)
    }

    /** Levenshtein-afstand, met een vroege stop boven 2. */
    fun distance(a: String, b: String): Int {
        if (a == b) return 0
        if (kotlin.math.abs(a.length - b.length) > 2) return 3
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    /** 2 = precies, 1 = één teken verschil, 0 = niets. */
    private fun match(read: Set<String>, actual: String, minLen: Int): Int {
        if (actual in read) return 2
        return if (actual.length >= minLen && read.any { it.length >= minLen && distance(it, actual) == 1 }) 1 else 0
    }

    private fun rarityLetter(c: Cand): Char? = when {
        c.basicLand -> 'L'
        c.rarity.startsWith("common") -> 'C'
        c.rarity.startsWith("uncommon") -> 'U'
        c.rarity.startsWith("rare") -> 'R'
        c.rarity.startsWith("mythic") -> 'M'
        c.rarity.startsWith("special") -> 'S'
        else -> null
    }

    /**
     * Kiest de print. [extraSets]/[extraNumbers]: wat de parser al las (telt als precies gelezen).
     * Null als er niets in de voetregel bij een print past (dan beslist de rest van de scanner, zoals vroeger).
     */
    fun pick(cands: List<Cand>, lines: List<String>, extraSets: List<String> = emptyList(), extraNumbers: List<String> = emptyList()): Pick? {
        if (cands.isEmpty()) return null
        val f = footer(lines)
        val nums = f.numbers + extraNumbers.mapNotNull { digits(it) ?: it.uppercase() }
        val sets = f.sets + extraSets.map { it.uppercase() }
        data class S(val c: Cand, val set: Int, val nr: Int, val total: Double)
        val scored = cands.map { c ->
            val n = c.number.uppercase().trimStart('0').ifEmpty { "0" }
            val (llcNr, llcSet) = llcScore(f.llc, n, c.total)
            val nr = maxOf(llcNr, match(nums, n, 2).let { if (it == 0 && n in f.loose) 2 else it })
            val st = maxOf(llcSet, match(sets, c.set.uppercase(), 3))
            val rar = if (f.rarity != null && rarityLetter(c) == f.rarity) 0.5 else 0.0
            val yr = if (f.year != null && c.year == f.year) 0.5 else 0.0
            S(c, st, nr, st + nr + rar + yr)
        }.sortedByDescending { it.total }
        val best = scored.first()
        // Te weinig bewijs (bijv. alleen een nummer op één teken na): geen keuze, de rest van de scanner beslist.
        if (best.set + best.nr == 0 || best.total < 2.0) return null
        val second = scored.getOrNull(1)?.total ?: -10.0
        if (best.total <= second) return null
        // Zeker: set en nummer precies, of één van beide precies en de ander op één teken na met ruime voorsprong.
        val sure = (best.set == 2 && best.nr == 2 && best.total - second >= 1.0) ||
            (best.set + best.nr == 3 && best.total - second >= 2.0)
        // Welke gelezen nummers er waren: om een verkeerde keuze te kunnen uitzoeken (Eternal Wanderer 422 i.p.v. 335).
        val read = (nums + f.loose + f.llc).take(4).joinToString(",")
        val why = "set ${listOf("-", "~", "=")[best.set]} nr ${listOf("-", "~", "=")[best.nr]} · ${"%.1f".format(java.util.Locale.ROOT, best.total)} tegen ${"%.1f".format(java.util.Locale.ROOT, second.coerceAtLeast(0.0))}" +
            (if (read.isNotEmpty()) " · gelezen $read" else "")
        return Pick(best.c, sure, best.total, why, best.nr == 2)
    }

    /**
     * Nummer en settotaal uit de copyrightregel van oude kaarten ("LLC 10/249"). Zonder / gelezen ("81249", "10240",
     * "2207219") telt het alleen als de rest na het nummer (eventueel na één teken voor de /) op het totaal van de set
     * lijkt, anders zou "1" in "10240" ook passen. Geeft (nummerpunten, setpunten): het totaal wijst de set aan
     * (2 = precies, 1 = één teken verschil). Testset 30 en 31 (M13): zonder setveld alles oranje, terwijl het er stond.
     */
    fun llcScore(llc: Set<String>, number: String, total: Int?): Pair<Int, Int> {
        if (llc.isEmpty() || number.isEmpty() || !number.all { it.isDigit() }) return 0 to 0
        val tot = total?.toString()
        var best = 0 to 0
        for (s in llc) {
            val rests: List<String>
            if ('/' in s) {
                if (s.substringBefore('/').trimStart('0') != number) continue
                rests = listOf(s.substringAfter('/').filter { it.isDigit() })
            } else {
                val v = s.trimStart('0')
                if (!v.startsWith(number)) continue
                val r = v.drop(number.length)
                // De / zelf wordt soms als 1 of 7 gelezen ("2207219": 220, de 7 is de /, dan 219 voor 249).
                rests = if (r.firstOrNull() in setOf('1', '7')) listOf(r, r.drop(1)) else listOf(r)
            }
            val setPts = if (tot == null) 0 else if (tot in rests) 2 else if (rests.any { it.length in 2..4 && distance(it, tot) <= 1 }) 1 else 0
            val pair = when {
                setPts > 0 -> 2 to setPts
                '/' in s -> 2 to 0
                else -> 0 to 0
            }
            if (pair.first + pair.second > best.first + best.second) best = pair
        }
        return best
    }

    /** Art Series-kaarten, tokens en emblemen zijn geen prints van een speelkaart. */
    fun notACard(name: String, typeLine: String): Boolean {
        val halves = name.split(" // ")
        return typeLine.startsWith("Card") || typeLine.contains("Token") || typeLine.startsWith("Emblem") ||
            (halves.size == 2 && halves[0].equals(halves[1], true))
    }
}
