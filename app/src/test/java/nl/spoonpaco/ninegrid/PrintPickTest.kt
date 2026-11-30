package nl.spoonpaco.ninegrid

import nl.spoonpaco.ninegrid.domain.OcrLine
import nl.spoonpaco.ninegrid.domain.PrintPick
import nl.spoonpaco.ninegrid.domain.ScanParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.9.17: voetregels uit de losse kaarten van 23 nov (testset/losse-kaarten), precies zoals ML Kit ze las. */
class PrintPickTest {
    private fun single(vararg bottom: String) = ScanParser.analyzeSingle(
        listOf(OcrLine("Burglar Rat", 50f, 20f), OcrLine("Creature — Rat", 50f, 170f)) + bottom.mapIndexed { i, t -> OcrLine(t, 50f, 280f + i * 6f) }, 100, 300, null,
    ).slots.single()

    @Test
    fun parserReadsGluedAndMisreadNumbers() {
        // Het © van de copyrightregel werd als C gelezen: "C 2024" mag het nummer erboven niet tegenhouden.
        assertEquals("170", single("C O17o", "FDN EN TYLER WALPOLE", "H & C 2024 W'izards of the Coast").collectorNumber)
        assertEquals("98", single("CO098", "FDN EN PAOLO PARENTE", "M&C 2024 W'izards of the Coast").collectorNumber)
        assertEquals("165", single("C O16s", "TM &C 2024 Wzards of the Coast", "FDNEN ANTHONY FRANCISCO").collectorNumber)
        assertEquals("68", single("c o068", "FDN EN RINA NoRDSOL").collectorNumber)
        assertEquals("146", single("U0146", "FDN EN >WINONA NELSON").collectorNumber)
        assertEquals("284", single("L0284", "FDNEN DANIEL LIUNGGREN").collectorNumber)
        assertEquals("FDN", single("L0284", "FDNEN DANIEL LIUNGGREN").setCode)
        // Een jaartal blijft geen nummer.
        assertNull(single("H & C 2024 W'izards of the Coast").collectorNumber)
    }

    @Test
    fun footerTokens() {
        val f = PrintPick.footer(listOf("S0130", "FDNN EVYN ONG", "M&2024W'as f the Cast", "FON EN EVYN FUNG"))
        assertTrue(f.numbers.contains("130")); assertTrue(f.sets.contains("FON")); assertEquals("2024", f.year)
        assertTrue(PrintPick.footer(listOf("FDN•ENDIMITAR MARINSKI")).sets.contains("FDN"))
        assertTrue(PrintPick.footer(listOf("RO122")).numbers.contains("122"))
        // Regeltekst levert geen setcode op ("token" is geen TOK).
        assertTrue(PrintPick.footer(listOf("Destroy target creature. Create a Food token.")).sets.isEmpty())
    }

    private val cathar = listOf(
        PrintPick.Cand("fdn", "fdn", "139", "common", "2024"),
        PrintPick.Cand("mid", "mid", "17", "common", "2021"),
        PrintPick.Cand("sld", "sld", "7132", "rare", "2023"),
    )

    @Test
    fun catharCommandoHalfReadIsOrangeButRight() {
        val p = PrintPick.pick(cathar, listOf("S0130", "FDNN EVYN ONG", "M&2024W'as f the Cast", "FON EN EVYN FUNG"))
        assertNotNull(p); assertEquals("fdn", p!!.cand.id); assertFalse("half gelezen is nooit zeker", p.sure)
    }

    @Test
    fun snakeskinVeilByNumberAndSetIsSure() {
        val cands = listOf(PrintPick.Cand("fdn", "fdn", "233", "uncommon", "2024"), PrintPick.Cand("kld", "kld", "178", "common", "2016"))
        val p = PrintPick.pick(cands, listOf("U 0233", "FDN EN >DAN MURAYAMA SCOTT", "IM&2024 Wizards of thc Coast"))!!
        assertEquals("fdn", p.cand.id); assertTrue(p.sure)
    }

    @Test
    fun withinAKnownSetHalfReadNumberPicksTheRightVariant() {
        val cands = listOf(PrintPick.Cand("176", "lci", "176", "common"), PrintPick.Cand("378", "lci", "378", "common"))
        val p = PrintPick.pick(cands, listOf("C 0170", "LCI EN JOHN DOE"), extraSets = listOf("LCI"))!!
        assertEquals("176", p.cand.id)
        // Niets in de voetregel dat de prints onderscheidt: geen keuze.
        assertNull(PrintPick.pick(cands, listOf("LCI EN JOHN DOE"), extraSets = listOf("LCI")))
    }

    /** Testset 23 nov: een los "200" mocht niet JMP 201 kiezen; en alleen een nummer zonder set is nooit zeker. */
    @Test
    fun looseNumberIsWeakAndNumberAloneIsNotSure() {
        val pie = listOf(PrintPick.Cand("fdn", "fdn", "169", "uncommon", "2024"), PrintPick.Cand("jmp", "jmp", "201", "uncommon", "2020"))
        assertNull(PrintPick.pick(pie, listOf("200", "200", "FONNEN IoLTAN BoROS")))
        val islands = listOf(PrintPick.Cand("tmt", "tmt", "254", "common", "2025", basicLand = true), PrintPick.Cand("fdn", "fdn", "284", "common", "2024", basicLand = true))
        val p = PrintPick.pick(islands, listOf("L 0254", "N&2024 Wards of the Cosst"))
        assertFalse(p?.sure == true)
    }

    /** Testset 23 nov: "Necrosquito" goed gelezen met nummer 1 (een andere kaart) is ruis; het buurvak-geval niet. */
    @Test
    fun numberNoise() {
        val n = nl.spoonpaco.ninegrid.domain.NumberNoise
        assertTrue(n.isNoise("Necrosquito", "Necrosquito", 1, "Adelaide, Hope of the Moon", listOf("Necrosquito", "1")))
        assertTrue(n.isNoise("Caparocti Sunborn", "Caparocti Sunborn", 1, null, listOf("440")))
        // Meer prints met die naam: dan moet het nummer kiezen, dus geen ruis.
        assertFalse(n.isNoise("Kinzu of the Bleak Coven", "Kinzu of the Bleak Coven", 3, "Glistening Deluge", emptyList()))
        // De naam van de kaart bij het nummer staat ook in de gelezen regels: misschien hoort de naamregel bij het buurvak.
        assertFalse(n.isNoise("Shock", "Shock", 1, "Lightning Bolt", listOf("Shock", "Lightning Bolt", "141")))
        // Naam zwak gelezen: nooit.
        assertFalse(n.isNoise("Undecealm Lch", "Underrealm Lich", 1, "Blade Instructor", emptyList()))
    }

    /** 0.9.19: half gelezen namen uit de testset van 23 nov. */
    @Test
    fun nameByLetters() {
        val rtr = listOf("Havoc Festival", "Hover Barrier", "Trained Caracal", "Wayfaring Temple", "Hellhole Flailer", "Vassal Soul")
        assertEquals("Havoc Festival", nl.spoonpaco.ninegrid.domain.NameLetters.best("avoc etva", rtr))
        val dmr = listOf("Tura Kennerüd, Skyknight", "Cackling Fiend", "Cleric of the Forward Order", "Denizen of the Deep", "Ertai's Scorn")
        assertEquals("Tura Kennerüd, Skyknight", nl.spoonpaco.ninegrid.domain.NameLetters.best("ierüd, Skyknight", dmr))
        // Te kort, of twee namen passen even goed: niets.
        assertNull(nl.spoonpaco.ninegrid.domain.NameLetters.best("orm", dmr))
        assertNull(nl.spoonpaco.ninegrid.domain.NameLetters.best("Grizzly", listOf("Grizzly Bears", "Grizzly Fate")))
        // Regeltekst lijkt op geen enkele naam.
        assertNull(nl.spoonpaco.ninegrid.domain.NameLetters.best("Whenever a creature enters the battlefield", dmr))
    }

    /** 0.9.19: het plaatje kiest alleen tussen prints met een ander plaatje. */
    @Test
    fun pictureChoosesOnlyBetweenDifferentArt() {
        fun v(vararg x: Float) = nl.spoonpaco.ninegrid.domain.PictureIndex.quantize(x)
        val a = v(1f, 0f, 0f, 0f); val b = v(0f, 1f, 0f, 0f); val bSame = v(0.98f, 0.2f, 0f, 0f)
        val ix = nl.spoonpaco.ninegrid.domain.PictureIndex("ONE", listOf("x1", "x2", "y"), listOf("Wanderer", "Wanderer", "Other"), listOf("11", "335", "5"), 4, a + b + v(0f, 0f, 1f, 0f))
        val photo = v(0.3f, 0.95f, 0f, 0f)
        val pp = ix.printChoice(photo, "Wanderer")!!
        assertEquals("335", pp.number); assertTrue(pp.usable)
        val same = nl.spoonpaco.ninegrid.domain.PictureIndex("ONE", listOf("k1", "k2"), listOf("Kinzu", "Kinzu"), listOf("406", "411"), 4, a + bSame)
        assertFalse(same.printChoice(v(0.9f, 0.4f, 0f, 0f), "Kinzu")!!.usable)
    }

    /** 0.9.20: loyalty van een planeswalker is geen nummer; een echte voetregel wel. */
    @Test
    fun planeswalkerLoyaltyIsNoNumber() {
        fun read(vararg bottom: String) = ScanParser.analyzeSingle(
            listOf(OcrLine("Tyvar Kell", 50f, 20f), OcrLine("Legendary Planeswalker - Tyvar", 50f, 170f)) + bottom.mapIndexed { i, t -> OcrLine(t, 50f, 270f + i * 6f) }, 100, 300, null,
        ).slots.single()
        assertNull(read("37", "3021Wirardh of th Cant").collectorNumber)
        assertEquals("198", read("3", "198/285 M", "KHM EN CHRIS RALLIS").collectorNumber)
    }

    @Test
    fun noFooterNoPick() {
        assertNull(PrintPick.pick(cathar, listOf("Cathar Commando", "Creature — Human Soldier")))
    }

    @Test
    fun artSeriesIsNotACard() {
        assertTrue(PrintPick.notACard("Snakeskin Veil // Snakeskin Veil", "Card // Card"))
        assertTrue(PrintPick.notACard("Rat", "Token Creature — Rat"))
        assertFalse(PrintPick.notACard("Fire // Ice", "Instant // Instant"))
        assertFalse(PrintPick.notACard("Snakeskin Veil", "Instant"))
    }

    // 30 nov: echte scans van 27 nov (testset 28–31), regels zoals ML Kit ze las.
    @Test
    fun setCodeRepairedAndFlavourIgnored() {
        val known = setOf("MH1", "M20", "WOT", "GRN", "DOM")
        assertEquals("MH1", ScanParser.repairSet("MHI", known))
        assertEquals("MH1", ScanParser.repairSet("MH1", known))
        assertNull(ScanParser.repairSet("MINUT", known))
        // Kleine setlijst (Scryfall-codes) telt ook.
        assertEquals("MH1", ScanParser.repairSet("MHI", setOf("mh1", "m20")))
        // Flavortekst is geen voetregel; "wOT-EN" (één kleine letter) wel.
        assertNull(ScanParser.setLangIn("\"Within minutes, the strange device was"))
        assertEquals("MH1", ScanParser.setLangIn("MH1EN~BEN Masra")?.groupValues?.get(1))
        assertEquals("MHI", ScanParser.setLangIn("MHI-ENBSTIN L DEHLARNE")?.groupValues?.get(1))
        assertEquals("WOT", ScanParser.setLangIn("wOT-ENDEMOCs")?.groupValues?.get(1))
        // Tweede leespoging vervangt een verzonnen set (MINUT) door de echte.
        val r = nl.spoonpaco.ninegrid.domain.SlotRead(5, "MINUT", null, "ES", listOf("Universal Automaton"), "Universal Automaton")
        val e = ScanParser.enrich(r, emptyList(), listOf("235/254 C", "MH1EN~BEN Masra"), setOf("mh1", "m20"))
        assertEquals("MH1", e.setCode); assertEquals("235", e.collectorNumber)
        // sanitize maakt van MHI weer MH1 in plaats van de set weg te gooien.
        val s = ScanParser.sanitize(nl.spoonpaco.ninegrid.domain.SlotRead(6, "MHI", "7", "", emptyList(), "Ephemerate"), known, true)
        assertEquals("MH1", s.setCode)
        // 30 nov: een tokenset (TAFR) wordt de set zelf.
        assertEquals("AFR", ScanParser.repairSet("TAFR", setOf("afr", "tafr")))
        assertEquals("AFR", ScanParser.sanitize(nl.spoonpaco.ninegrid.domain.SlotRead(5, "TAFR", "154", "", emptyList(), null), setOf("AFR", "TAFR"), true).setCode)
        assertEquals("TSP", ScanParser.repairSet("TSP", setOf("TSP", "SP")).let { it })
    }

    @Test
    fun oldFrameNumberAfterLlc() {
        // Testset 31 (M13 zonder set): het nummer staat achter "LLC", de / wordt vaak niet gelezen.
        assertEquals(2 to 2, PrintPick.llcScore(setOf("10/249"), "10", 249))
        assertEquals(2 to 2, PrintPick.llcScore(PrintPick.footer(listOf("1801993-3012 Wizards of the Coast LLC 81249")).llc, "81", 249))
        assertEquals(2 to 1, PrintPick.llcScore(PrintPick.footer(listOf("TH &C1993-2012 Wuards of the Coast LLC 10240")).llc, "10", 249))
        assertEquals(2 to 1, PrintPick.llcScore(PrintPick.footer(listOf("780199)-2012Wisrd of te Coase LLLC 91219")).llc, "91", 249))
        assertEquals(2 to 1, PrintPick.llcScore(setOf("2207219"), "220", 249))
        // "1" past ook voor in "10240", maar de rest lijkt niet op het totaal: telt niet.
        assertEquals(0 to 0, PrintPick.llcScore(setOf("10240"), "1", 249))
        // Zonder totaal en zonder /: niets (te los).
        assertEquals(0 to 0, PrintPick.llcScore(setOf("10240"), "10", null))
        // De printkiezer wordt zeker met het nummer en het totaal: M13 10, niet FDN 731.
        val cands = listOf(
            PrintPick.Cand("fdn", "fdn", "731", "uncommon", "2024", total = 291),
            PrintPick.Cand("m13", "m13", "10", "rare", "2012", total = 249),
        )
        val p = PrintPick.pick(cands, listOf("Crusader of Odric", "TH &C1993-2012 Wuards of the Coast LLC 10240"))
        assertEquals("m13", p?.cand?.id); assertTrue(p!!.sure)
    }
}
