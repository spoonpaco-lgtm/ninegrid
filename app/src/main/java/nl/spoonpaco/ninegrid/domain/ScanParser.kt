package nl.spoonpaco.ninegrid.domain

/** Een stuk herkende tekst met zijn positie op de foto (middelpunt, en linker- en bovenkant, in pixels). */
data class OcrLine(val text: String, val centerX: Float, val centerY: Float, val left: Float = centerX, val top: Float = centerY)

/** Een rechthoek op de foto, in pixels. */
data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
    val width get() = right - left
    val height get() = bottom - top
}

/** Uitkomst van een scan: de vakken, en hoeveel van het kader de tekst beslaat (0..1). */
data class ScanResult(val slots: List<SlotRead>, val coverage: Float, val linesInside: Int, val frame: Area? = null)

/** Wat de scanner in één vak van het 3x3-blad heeft gevonden. */
data class SlotRead(
    val slot: Int,
    val setCode: String?,
    val collectorNumber: String?,
    val language: String?,
    val lines: List<String>,
    val name: String? = null,
    /** Andere regels uit de bovenkant van het vak die een naam kunnen zijn, voor als de eerste niets oplevert. */
    val altNames: List<String> = emptyList(),
    /** Op de foto ziet het vak er leeg uit (geen kaart: weinig randen en structuur). */
    val looksEmpty: Boolean = false,
    /** Tussen set en taal staat een ster (★) in plaats van een punt: zo drukt Wizards foils. Een hint, geen zekerheid. */
    val foilStar: Boolean = false,
) {
    val complete get() = setCode != null && collectorNumber != null
}

/**
 * Zet de tekst van een foto om naar vakken 1 t/m 9 (1 = linksboven, 9 = rechtsonder) en zoekt per vak
 * de regel onderaan de kaart: nummer ("229/254 M" of "M 0074") en set met taal ("MH1 • EN").
 */
object ScanParser {
    // ML Kit leest kleine cijfers geregeld als O, I of l. Die drie tekens zijn op een kaartnummer
    // geen letters; een eventuele echte letter komt pas achter de cijfers (bijv. 123a).
    // Een nummer telt pas als er minstens één echt cijfer in staat (zie numberIn): een losse "I" of "LL" is ruis.
    private const val collectorDigits = "[0-9OIL]{1,4}"
    // Rarity-letters (C U R M S L T P) worden bewust uitgesloten: in "374 R" of "374M" hoort de letter niet bij het nummer.
    private const val collectorSuffix = "[ABDEFGHJKNQVWXYZ]?"
    private val collectorToken = "$collectorDigits$collectorSuffix"
    // "229/254 M", "0074/281 R", "250/271 R"
    // Het totaal heeft minstens 2 tekens, zodat kracht/weerstand ("2/2") niet als nummer telt.
    private val numberSlash = Regex("""(?<![A-Z0-9])($collectorToken)\s*/\s*([0-9OIL]{2,4})(?:\s*[CURMSLTP])?(?![0-9])""")
    // Nieuwe kaarten (2023+): "M 0074", "U 0859", "R 0049". Altijd drie of vier cijfers.
    // 0.9.17: ook aan elkaar ("CO098", "U0146") en met S voor 5 ("C O16S" = 165), uit de losse kaarten van 23 nov.
    private val numberLetterFirst = Regex("""(?<![A-Z0-9])([CURMSLTP])\s?([0-9OILS]{3,4}$collectorSuffix)(?![0-9])""")
    // "MH1 • EN", "WOT · EN", "CMM - EN", "LTC * EN"; bij foils staat er een ster: "MH1 ★ EN".
    // Het scheidingsteken leest de OCR vaak niet, dus dat is optioneel.
    private val setLang = Regex("""(?<![A-Z0-9])([A-Z0-9]{3,5})\s*([•·*.\-+°,★☆✩✭])?\s*(EN|DE|FR|IT|ES|PT|JA|JP|KO|RU|ZH|CS|CT|PH)(?![A-Z])""")
    private const val STARS = "★☆✩✭"

    // Extended art, borderless en showcase: alleen een nummer, zonder "/totaal" ("374 R", "374", "374M").
    private val numberAlone = Regex("""^\s*($collectorToken)\s*([CURMSLTP])?\s*$""")
    private val numberThenRarity = Regex("""^\s*($collectorToken)\s+[CURMSLTP](?![A-Z])""")
    // Op veel oudere kaarten staat de setcode zonder taalcode. We gebruiken hem pas als het vak ook
    // een verzamelnummer heeft, zodat bijvoorbeeld een stuk illustratorsnaam geen set wordt.
    private val bareSet = Regex("""^\s*([A-Z0-9]{3,5})\s*[•·*.\-+°,★☆✩✭]?\s*$""")
    private val notASet = setOf("ILLUS", "WOTC", "TM", "THE", "AND")

    /** Het kaartnummer in een (opgeschoonde, hoofdletter-)regel, of null. Een los nummer telt alleen onderaan de kaart. */
    private fun numberIn(t: String, bottom: Boolean): String? {
        fun real(v: String?) = v?.takeIf { x -> x.any { it.isDigit() } }
        val raw = numberSlash.findAll(t).firstNotNullOfOrNull { m -> real(m.groupValues[1])?.takeIf { real(m.groupValues[2]) != null } }
            // "C 2024 Wizards" (© gelezen als C) is het jaartal, geen nummer: verder zoeken in plaats van stoppen.
            ?: numberLetterFirst.findAll(t).firstNotNullOfOrNull { m -> real(m.groupValues[2])?.takeUnless { isCopyrightYear(normalizeNumber(it)) } }
        if (raw != null) return normalizeNumber(raw)
        if (!bottom) return null
        // Een los nummer. Een jaartal ("2023" uit "© 2023 Wizards of the Coast") is geen verzamelnummer.
        val alone = real((numberAlone.find(t) ?: numberThenRarity.find(t))?.groupValues?.get(1)) ?: return null
        return normalizeNumber(alone).takeUnless { isCopyrightYear(it) }
    }

    /** Een jaartal van de copyrightregel: vier cijfers tussen 2000 en 2030. */
    fun isCopyrightYear(n: String): Boolean {
        // "2025W" en "202W": het jaartal met de W van Wizards erachter (testset 17 nov).
        val digits = n.trimEnd('W', 'w')
        if (digits.length == 4 && digits.all { it.isDigit() } && digits.toInt() in 2000..2030) return true
        return digits.length < n.length && digits.length == 3 && digits.startsWith("20") && digits.all { it.isDigit() }
    }

    /** Setcode zonder taal ("MH2" alleen op een regel), of null. */
    private fun bareSetIn(t: String): String? = bareSet.matchEntire(t)?.groupValues?.get(1)?.takeIf { it !in notASet }?.let(::fixSetCode)

    private fun hasStar(text: String) = text.any { it in STARS }

    /** Van de code achter de setcode (FR, JP, CN ...) naar de taalcode van Scryfall; null = Engels. */
    fun scryfallLang(code: String?): String? = when (code?.uppercase()) {
        null, "", "EN" -> null
        "FR" -> "fr"; "DE" -> "de"; "IT" -> "it"; "ES" -> "es"; "PT" -> "pt"; "RU" -> "ru"
        "JP", "JA" -> "ja"; "KO" -> "ko"; "CN", "ZH", "CS" -> "zhs"; "TW", "CT" -> "zht"; "PH" -> "ph"
        else -> null
    }

    private val langMap = mapOf("EN" to "", "JA" to "JP", "ZH" to "CN", "CS" to "CN", "CT" to "TW")

    fun slotOf(x: Float, y: Float, width: Int, height: Int): Int {
        val col = (x / (width / 3f)).toInt().coerceIn(0, 2)
        val row = (y / (height / 3f)).toInt().coerceIn(0, 2)
        return row * 3 + col + 1
    }

    /** Het kader van het blad: de uiterste tekst op de foto, iets ruimer genomen. Valt terug op de hele foto. */
    internal data class Frame(val left: Float, val top: Float, val right: Float, val bottom: Float)

    /**
     * Het raster van het blad. Met een kader (de hoekjes in de camera) is dat kader het raster; de tekst mag het
     * alleen bijstellen als hij (bijna) het hele kader beslaat. Zo schuift een lege rij of kolom de andere kaarten
     * nooit een plek op. Ligt het blad te klein in beeld, dan waarschuwt de scanner al ("te ver weg").
     * Zonder kader (een foto uit de galerij) bepaalt de tekst het raster, zoals voorheen.
     */
    private fun frameOf(lines: List<OcrLine>, width: Int, height: Int, bounds: Area? = null): Frame {
        val full = bounds?.let { Frame(it.left, it.top, it.right, it.bottom) } ?: Frame(0f, 0f, width.toFloat(), height.toFloat())
        if (lines.size < 6) return full
        val minX = lines.minOf { it.centerX }; val maxX = lines.maxOf { it.centerX }
        val minY = lines.minOf { it.centerY }; val maxY = lines.maxOf { it.centerY }
        val padX = (maxX - minX) * 0.06f; val padY = (maxY - minY) * 0.04f
        val f = Frame((minX - padX).coerceAtLeast(full.left), (minY - padY).coerceAtLeast(full.top), (maxX + padX).coerceAtMost(full.right), (maxY + padY).coerceAtMost(full.bottom))
        val fw = f.right - f.left; val fh = f.bottom - f.top
        val bw = full.right - full.left; val bh = full.bottom - full.top
        if (bounds != null) {
            // Alleen als de tekst (bijna) het hele kader beslaat, mag hij het raster een beetje bijstellen.
            val coversAll = fw >= bw * 0.85f && fh >= bh * 0.85f
            return if (coversAll) f else full
        }
        // Zonder kader: te klein (bijvoorbeeld maar één rij kaarten tekst gevonden)? Dan de hele foto.
        if (fw < bw * 0.4f || fh < bh * 0.4f) return full
        return fixStretch(f, maxX - minX, maxY - minY, full)
    }

    // Kaartmaten (63 x 88 mm): een rij is ongeveer 1,4 keer zo hoog als een kolom breed is.
    private const val CARD_RATIO = 1.4f
    // Een volledig blad: de tekst beslaat in de breedte ongeveer 2,35 kolommen (van het begin van de voetregel links
    // tot het midden van de tekst rechts) en in de hoogte ongeveer 2,86 rijen (van de naam boven tot de voetregel onder).
    private const val TEXT_COLS = 2.35f
    private const val TEXT_ROWS = 2.86f

    /**
     * Een foto zonder kader: is een rij of kolom leeg, dan is de omhullende van de tekst te klein en worden de
     * andere vakken uitgerekt (de naam en de voetregel van één kaart komen dan in verschillende vakken terecht).
     * De verhouding hoogte/breedte van de tekst verraadt dat: bij een volledig blad is die ongeveer 1,7.
     * Onder 1,4 ontbreken rijen, boven 2,1 ontbreken kolommen. Dan kloppen de kaartmaten in de andere richting,
     * en de ontbrekende richting volgt daaruit (3 rijen = 3 x 1,4 kolommen); vult dat de foto, dan de hele foto.
     */
    internal fun fixStretch(f: Frame, textW: Float, textH: Float, full: Frame): Frame {
        if (textW <= 0f || textH <= 0f) return f
        val ratio = textH / textW
        return when {
            ratio < 1.4f -> {
                val (top, bottom) = spanOf(3f * CARD_RATIO * (textW / TEXT_COLS), full.top, full.bottom)
                Frame(f.left, top, f.right, bottom)
            }
            ratio > 2.1f -> {
                val (left, right) = spanOf(3f * (textH / TEXT_ROWS) / CARD_RATIO, full.left, full.right)
                Frame(left, f.top, right, f.bottom)
            }
            else -> f
        }
    }

    /** Het blad beslaat [span] van het stuk [lo]..[hi]: vult dat (bijna) alles, dan alles; anders in het midden. */
    private fun spanOf(span: Float, lo: Float, hi: Float): Pair<Float, Float> {
        val size = hi - lo
        if (span >= size * 0.8f) return lo to hi
        val mid = (lo + hi) / 2f
        return (mid - span / 2f) to (mid + span / 2f)
    }

    private fun slotIn(f: Frame, x: Float, y: Float): Int {
        val col = ((x - f.left) / ((f.right - f.left) / 3f)).toInt().coerceIn(0, 2)
        val row = ((y - f.top) / ((f.bottom - f.top) / 3f)).toInt().coerceIn(0, 2)
        return row * 3 + col + 1
    }

    /** Ziet eruit als een kaartnaam: vooral letters, geen verzamelregel. */
    private fun nameCandidate(raw: String): String? {
        // Behoud //: Scryfall gebruikt dit voor split- en dubbelzijdige kaarten.
        val t = raw.replace(Regex("""[^\p{L} ,'/\-]"""), " ").replace(Regex("""\s+"""), " ").trim()
        if (t.length < 3 || t.length > 45) return null
        val letters = t.count { it.isLetter() }
        if (letters < 3 || letters < raw.length * 0.6) return null
        val up = raw.uppercase()
        if (numberSlash.containsMatchIn(up) || numberLetterFirst.containsMatchIn(up) || setLang.containsMatchIn(up)) return null
        if (Regex("""(?i)^(legendary|creature|instant|sorcery|artifact|enchantment|land|planeswalker|basic|tribal|kindred|battle)\b""").containsMatchIn(t)) return null
        if (Regex("""(?i)illus|wizards|™|©""").containsMatchIn(raw)) return null
        return t
    }

    /**
     * Leest een foto. Met [crop] telt alleen tekst binnen het richtkader mee, zodat een half zichtbaar
     * volgend blad de vakken niet verschuift.
     */
    /**
     * [setNames]: de namen van de opgegeven set (leeg als er geen set is). Bij een foto zonder kader leggen die het
     * raster op de gevonden namen (zie [NameGrid]); lukt dat niet, dan het raster uit de tekst zoals voorheen.
     */
    fun analyze(all: List<OcrLine>, width: Int, height: Int, crop: Area? = null, setNames: Collection<String> = emptyList()): ScanResult {
        val lines = if (crop != null) all.filter { crop.contains(it.centerX, it.centerY) } else mainBlock(all, width, height)
        val area = crop ?: Area(0f, 0f, width.toFloat(), height.toFloat())
        val coverage = if (lines.size < 2) 0f else {
            val w = (lines.maxOf { it.centerX } - lines.minOf { it.centerX }) / area.width
            val h = (lines.maxOf { it.centerY } - lines.minOf { it.centerY }) / area.height
            (w.coerceIn(0f, 1f) * h.coerceIn(0f, 1f))
        }
        val named = if (crop == null && setNames.isNotEmpty()) NameGrid.frame(lines, setNames, width, height) else null
        val (slots, frame) = parseWithFrame(lines, width, height, crop, named)
        return ScanResult(slots, coverage, lines.size, frame)
    }

    /**
     * Een foto zonder kader (galerij): alleen het blok tekst van het blad zelf. Tekst die door een lege strook van
     * het blad gescheiden is en weinig regels heeft (kaartruggen van de buurpagina, een stukje volgend blad), telt
     * niet mee; anders trekt die het raster scheef en komen namen in de verkeerde vakken (testset 18 nov, WAR-blad).
     * Een lege kolom midden op het blad blijft staan: aan beide kanten zit dan veel tekst.
     */
    fun mainBlock(lines: List<OcrLine>, width: Int, height: Int): List<OcrLine> {
        if (lines.size < 12) return lines
        // Alleen links en rechts (de buurpagina in een map). Boven en onder niet: tussen de naam en de typeregel
        // van een kaart zit de illustratie zonder tekst, en dat gat zou de namen van de bovenste rij laten wegvallen.
        return trimEdges(lines, width * GAP_SHARE) { it.centerX }
    }

    /** Losse tekst moet minstens zo ver van het blad liggen (deel van de foto) om weg te vallen. */
    private const val GAP_SHARE = 0.06f
    /** En hoogstens zo'n deel van alle regels hebben. */
    private const val EDGE_SHARE = 0.15f

    /** Verdeelt de regels langs één as in groepen gescheiden door een gat groter dan [gap]; kleine groepen aan de rand vallen weg. */
    internal fun trimEdges(lines: List<OcrLine>, gap: Float, pos: (OcrLine) -> Float): List<OcrLine> {
        val sorted = lines.sortedBy(pos)
        val groups = mutableListOf(mutableListOf(sorted.first()))
        for (i in 1 until sorted.size) {
            if (pos(sorted[i]) - pos(sorted[i - 1]) > gap) groups += mutableListOf<OcrLine>()
            groups.last() += sorted[i]
        }
        if (groups.size < 2) return lines
        var from = 0; var to = groups.size - 1
        while (from < to && groups[from].size < lines.size * EDGE_SHARE) from++
        while (to > from && groups[to].size < lines.size * EDGE_SHARE) to--
        return groups.subList(from, to + 1).flatten()
    }

    /** De regels die op een kaartnaam lijken, in volgorde (voor een gedraaid gelezen vak). */
    fun nameLines(lines: List<String>): List<String> = lines.mapNotNull { nameCandidate(it) }.distinct()

    private fun looseName(raw: String): String? {
        val t = raw.replace(Regex("""[^\p{L} ,'/\-]"""), " ").replace(Regex("""\s+"""), " ").trim()
        if (t.length < 4 || t.length > 45) return null
        return if (t.count { it.isLetter() } >= raw.length * 0.5) t else null
    }

    /** De set die op een blad het vaakst voorkomt, als die duidelijk de meerderheid is. */
    fun dominantSet(reads: List<SlotRead>): String? {
        val sets = reads.mapNotNull { it.setCode }
        if (sets.size < 2) return null
        val (best, n) = sets.groupingBy { it }.eachCount().maxBy { it.value }
        // Alleen bij een duidelijke meerderheid: meer dan de helft van alle gelezen sets.
        return if (n >= 2 && n * 2 > sets.size) best else null
    }

    fun parse(lines: List<OcrLine>, width: Int, height: Int, crop: Area? = null): List<SlotRead> = parseWithFrame(lines, width, height, crop).first

    private fun parseWithFrame(lines: List<OcrLine>, width: Int, height: Int, crop: Area?, named: Area? = null): Pair<List<SlotRead>, Area> {
        val frame = named?.let { Frame(it.left, it.top, it.right, it.bottom) } ?: frameOf(lines, width, height, crop)
        val cellH = (frame.bottom - frame.top) / 3f
        val bySlot = lines.groupBy { slotIn(frame, it.centerX, it.centerY) }
        val slots = (1..9).map { slot ->
            val row = (slot - 1) / 3
            readRegion(slot, bySlot[slot].orEmpty(), frame.top + row * cellH, cellH)
        }
        return slots to Area(frame.left, frame.top, frame.right, frame.bottom)
    }

    /** Leest één kaart: naam bovenaan, nummer, set en taal onderaan. */
    private fun readRegion(slot: Int, ls: List<OcrLine>, regionTop: Float, regionH: Float): SlotRead {
        var number: String? = null
        var set: String? = null
        var lang: String? = null
        var setWithoutLanguage: String? = null
        var star = false
        // 0.9.20: planeswalkers hebben losse getallen onderaan (loyalty "3", "+1"): alleen een nummer met
        // zeldzaamheidsletter of /totaal telt (testset 24: Aminatou en Tyvar Kell kregen nr 37).
        val walker = isWalker(ls.map { it.text })
        // Onderste regels eerst: de verzamelregel staat onderaan de kaart.
        for (l in ls.sortedByDescending { it.centerY }) {
            val t = cleanup(l.text)
            val inBottom = l.centerY > regionTop + regionH * 0.78f
            if (number == null) number = numberIn(t, inBottom && !walker)
            if (set == null) {
                setLangIn(l.text)?.let {
                    set = fixSetCode(it.groupValues[1])
                    lang = langMap[it.groupValues[3]] ?: it.groupValues[3]
                }
                if (inBottom && set == null && setWithoutLanguage == null) setWithoutLanguage = bareSetIn(t)?.takeIf { c -> c.any { it.isDigit() } && c.any { it.isLetter() } }
            }
            // De ster van een foil staat in de verzamelregel, onderaan de kaart.
            if (inBottom && hasStar(l.text)) star = true
        }
        // Een setcode zonder taal telt in de eerste ronde alleen als er letters én een cijfer in staan (MH2, M20):
        // losse woorden en jaartallen onderaan de kaart zagen er als setcode uit en hielden het opnieuw lezen tegen.
        // Codes met alleen letters (ODY) gelden pas na opnieuw lezen en als de set bestaat, zie enrich().
        if (set == null && number != null) set = setWithoutLanguage
        // De naam staat bovenaan de kaart: de bovenste regel in het bovenste deel die op een naam lijkt.
        val top = ls.filter { it.centerY < regionTop + regionH * 0.35f }.sortedBy { it.centerY }
        val names = top.mapNotNull { nameCandidate(it.text) }.distinct()
        // Ruimer: ook regels uit de bovenste helft die vooral uit letters bestaan.
        val loose = ls.filter { it.centerY < regionTop + regionH * 0.5f }.sortedBy { it.centerY }
            .mapNotNull { looseName(it.text) }.filter { it !in names }.distinct()
        val name = names.firstOrNull()
        val alt = (names.drop(1) + loose).take(4)
        return SlotRead(slot, set, number, lang, ls.sortedBy { it.centerY }.map { it.text }, name, alt, foilStar = star)
    }

    /** Een planeswalker (typeregel): dan zijn losse getallen onderaan loyalty, geen verzamelnummer. */
    fun isWalker(lines: List<String>) = lines.any { it.contains("planeswalker", ignoreCase = true) }

    /** Mist dit vak naam, set of nummer? Dan loont opnieuw lezen van uitvergrote stroken. */
    fun needsReread(r: SlotRead) = r.lines.isNotEmpty() && (r.name == null || r.setCode == null || r.collectorNumber == null)

    /**
     * Vult een vak aan met wat er in de uitvergrote stroken gelezen is: de bovenste strook (naam) en de
     * onderste strook (nummer, set, taal). Alleen wat nog ontbrak wordt ingevuld.
     */
    fun enrich(r: SlotRead, top: List<String>, bottom: List<String>, knownSets0: Set<String> = emptySet()): SlotRead {
        val knownSets = knownSets0.mapTo(HashSet()) { it.uppercase() }
        var number = r.collectorNumber; var set = r.setCode; var lang = r.language
        var setWithoutLanguage: String? = null
        val walker = isWalker(r.lines + bottom)
        for (raw in bottom) {
            val t = cleanup(raw)
            if (number == null) number = numberIn(t, bottom = !walker)
            // 0.9.20: ook een gelezen set die niet bestaat vervangen (testset 28: "MINUTES," uit de flavortekst werd
            // set MINUT, de echte voetregel "MH1EN" kwam pas in de tweede leespoging en telde dan niet meer).
            val cur = set
            if (cur == null || (knownSets.isNotEmpty() && cur !in knownSets && repairSet(cur, knownSets) == null)) {
                setLangIn(raw)?.let { m -> repairSet(fixSetCode(m.groupValues[1]), knownSets)?.let { set = it; lang = langMap[m.groupValues[3]] ?: m.groupValues[3] } }
                if (set == null && setWithoutLanguage == null) setWithoutLanguage = bareSetIn(t)?.takeIf { it in knownSets0 }
            }
        }
        // Alleen een bekende setcode telt, anders is het een willekeurig woord.
        if (set == null && number != null) set = setWithoutLanguage
        val name = r.name ?: top.firstNotNullOfOrNull { nameCandidate(it) }
        return r.copy(collectorNumber = number, setCode = set, language = lang, name = name, lines = r.lines + top + bottom, foilStar = r.foilStar || bottom.any { hasStar(it) })
    }

    /**
     * Haalt verzonnen set en taal uit een vak. De voetregel is klein en wordt vaak verkeerd gelezen ("ONE•EN" als
     * "EATUR ES"): een setcode die niet bestaat is er dan geen, en de taal die ermee werd gelezen ook niet.
     * Een niet-Engelse taal telt alleen als de gelezen naam geen Engelse kaartnaam is ([nameIsEnglish]), en zonder
     * naam alleen bij een volledige set + nummer. Zonder setlijst ([knownSets] leeg) blijft de set zoals hij is.
     */
    fun sanitize(r: SlotRead, knownSets: Set<String>, nameIsEnglish: Boolean): SlotRead {
        var set = r.setCode; var lang = r.language
        if (knownSets.isNotEmpty() && set != null) {
            val fixed = repairSet(set, knownSets)
            if (fixed != null) set = fixed else { set = null; lang = null }
        }
        // Een jaartal van de copyrightregel is geen kaartnummer, ook niet als het via de tweede leespoging binnenkwam.
        if (r.collectorNumber != null && isCopyrightYear(r.collectorNumber)) return r.copy(setCode = set, language = lang, collectorNumber = null).let { sanitize(it, knownSets, nameIsEnglish) }
        if (!lang.isNullOrEmpty()) {
            if (nameIsEnglish) lang = null
            else if (r.name == null && !(set != null && r.collectorNumber != null)) lang = null
        }
        return if (set == r.setCode && lang == r.language) r else r.copy(setCode = set, language = lang)
    }

    /**
     * De set die op het blad overheerst wint van één verlezen set: past de naam (en het nummer, als dat gelezen is)
     * in de overheersende set, dan hoort de kaart daar. [fits] zegt of de naam/het nummer van dat vak in die set bestaat.
     */
    fun alignToPage(reads: List<SlotRead>, forcedSet: String?, fits: (set: String, read: SlotRead) -> Boolean): List<SlotRead> {
        if (forcedSet != null) return reads
        val page = dominantSet(reads) ?: return reads
        return reads.map { r ->
            if (r.setCode == null || r.setCode == page || r.name == null && r.collectorNumber == null) r
            else if (fits(page, r)) r.copy(setCode = page, language = if (r.language.isNullOrEmpty()) r.language else null)
            else r
        }
    }

    /** Eén losse kaart in het kader: alle tekst hoort bij die kaart. */
    fun analyzeSingle(all: List<OcrLine>, width: Int, height: Int, crop: Area?): ScanResult {
        val lines = if (crop != null) all.filter { crop.contains(it.centerX, it.centerY) } else mainBlock(all, width, height)
        val area = crop ?: Area(0f, 0f, width.toFloat(), height.toFloat())
        if (lines.isEmpty()) return ScanResult(listOf(SlotRead(1, null, null, null, emptyList())), 0f, 0, area)
        // De kaart zelf: van de bovenste tot de onderste regel, iets ruimer.
        val minY = lines.minOf { it.centerY }; val maxY = lines.maxOf { it.centerY }
        val pad = (maxY - minY) * 0.04f
        val top = (minY - pad).coerceAtLeast(area.top); val h = (maxY + pad).coerceAtMost(area.bottom) - top
        val coverage = ((maxY - minY) / area.height).coerceIn(0f, 1f)
        return ScanResult(listOf(readRegion(1, lines, top, h.coerceAtLeast(1f))), coverage, lines.size, area)
    }

    /** OCR haalt soms tekens door elkaar. */
    private fun cleanup(s: String): String = s.uppercase()
        .replace('•', '•')
        .replace(Regex("""\s+"""), " ")

    /** Normaliseert alleen cijfers in een OCR-gelezen verzamelnummer. */
    private fun normalizeNumber(raw: String): String = raw.uppercase().map {
        when (it) {
            'O' -> '0'
            'I', 'L' -> '1'
            'S' -> '5'
            else -> it
        }
    }.joinToString("").trimStart('0').ifEmpty { "0" }

    /**
     * Setcode met taal in een regel zoals gelezen. De voetregel is in hoofdletters; regeltekst en flavortekst niet
     * ("Within minutes," leverde set MINUT met taal ES op, testset 28). Een code met meer dan één kleine letter telt niet
     * ("wOT-EN" telt wel).
     */
    fun setLangIn(text: String): MatchResult? {
        val raw = text.replace(Regex("""\s+"""), " ")
        val up = raw.uppercase()
        fun ok(m: MatchResult) = up.length != raw.length || raw.substring(m.range.first, m.range.last + 1).count { it.isLowerCase() } <= 1
        // Met een duidelijk scheidingsteken mag de naam van de artiest eraan vast zitten ("MHI-ENBSTIN", "wOT-ENDEMOCs").
        return setLang.findAll(up).firstOrNull(::ok) ?: setLangGlued.findAll(up).firstOrNull(::ok)
    }
    private val setLangGlued = Regex("""(?<![A-Z0-9])([A-Z0-9]{3,5})\s*([•·*\-+°★☆✩✭])\s*(EN|DE|FR|IT|ES|PT|JA|JP|KO|RU|ZH|CS|CT|PH)""")

    /**
     * Een gelezen setcode die niet bestaat, met I/1 en O/0 verwisseld ("MHI" → MH1, testset 28 en 29).
     * Zonder setlijst blijft hij zoals hij is; null als ook geen variant bestaat.
     */
    fun repairSet(code: String, knownSets: Set<String>): String? {
        val c = code.uppercase()
        val known = if (knownSets.all { k -> k.none { it.isLowerCase() } }) knownSets else knownSets.mapTo(HashSet()) { it.uppercase() }
        if (known.isEmpty()) return c
        // Een tokenset (T + set: TAFR) staat in de setlijst, maar een kaart in een binder is bijna altijd de set zelf
        // (testset 24, 30 nov: Magic Missile las "TAFR" en werd niet gevonden).
        if (c.length == 4 && c[0] == 'T' && c.drop(1) in known) return c.drop(1)
        if (c in known) return c
        val opts = mapOf('I' to "I1", '1' to "1I", 'L' to "L1", 'O' to "O0", '0' to "0O")
        var variants = listOf("")
        for (ch in c) variants = variants.flatMap { v -> (opts[ch] ?: ch.toString()).map { v + it } }.take(64)
        return variants.filter { it in known }.singleOrNull()
    }

    /** Setcodes beginnen meestal met letters; een 0 aan het begin is bijna altijd een O. */
    fun fixSetCode(code: String): String {
        val c = code.uppercase()
        return if (c.firstOrNull() == '0') "O" + c.drop(1) else c
    }

    /** Alternatieven voor als de eerste poging bij Scryfall niets vindt (O/0 en I/1 verwisseld). */
    fun alternatives(set: String, number: String): List<Pair<String, String>> {
        val sets = linkedSetOf(set, set.replace('0', 'O'), set.replace('O', '0'), set.replace('1', 'I'), set.replace('I', '1'))
        val nums = linkedSetOf(number, number.replace('O', '0'), number.replace('I', '1'))
        return sets.flatMap { s -> nums.map { n -> s to n } }.filter { it != (set to number) }
    }
}

/**
 * Lege vakken herkennen aan het beeld: een kaart heeft randen, tekst en een tekening, een leeg vakje in een map
 * is egaal. Rekent met grijswaarden (0..255) van een verkleind stuk uit het midden van het vak.
 */
object EmptySlots {
    /** Gemiddeld verschil tussen buren: hoeveel "structuur" er in het beeld zit. */
    fun energy(gray: IntArray, w: Int, h: Int): Double {
        if (w < 2 || h < 2 || gray.size < w * h) return 0.0
        var sum = 0L; var n = 0
        for (y in 0 until h - 1) for (x in 0 until w - 1) {
            val v = gray[y * w + x]
            sum += kotlin.math.abs(v - gray[y * w + x + 1]) + kotlin.math.abs(v - gray[(y + 1) * w + x])
            n += 2
        }
        return if (n == 0) 0.0 else sum.toDouble() / n
    }

    /**
     * Welke vakken leeg zijn. Vergelijkt met de vakken waar wel tekst is gelezen (die bevatten zeker een kaart):
     * leeg = minder dan 35% van hun structuur, of in elk geval minder dan [floor]. Een vak waar helemaal
     * geen tekst is gelezen ([noLines]) mag wat hoger liggen (70%): lege hoesjes met glans of een streeppatroon
     * hebben veel structuur, maar een kaart geeft bijna altijd wel een regel tekst. Zonder vakken met tekst alleen de vaste grens.
     */
    fun decide(energies: Map<Int, Double>, hasText: Set<Int>, floor: Double = 3.0, noLines: Set<Int> = emptySet()): Set<Int> {
        val ref = energies.filterKeys { it in hasText }.values.sorted().let { if (it.size >= 2) it[it.size / 2] else null }
        return energies.filter { (slot, e) ->
            if (slot in hasText) return@filter false
            val limit = if (ref != null) maxOf(floor, ref * (if (slot in noLines) 0.7 else 0.35)) else floor * 1.5
            e < limit
        }.keys
    }
}
