package nl.spoonpaco.ninegrid.ui.screens

import nl.spoonpaco.ninegrid.ui.theme.NgSpace
import nl.spoonpaco.ninegrid.ui.theme.NgText
import nl.spoonpaco.ninegrid.ui.theme.NgShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.spoonpaco.ninegrid.R
import nl.spoonpaco.ninegrid.data.db.EntryWithPrint
import nl.spoonpaco.ninegrid.data.db.Snapshot
import nl.spoonpaco.ninegrid.domain.Money
import nl.spoonpaco.ninegrid.ui.AppViewModel
import nl.spoonpaco.ninegrid.ui.overview.HistoryChart
import nl.spoonpaco.ninegrid.ui.overview.Series
import nl.spoonpaco.ninegrid.ui.theme.LocalNgExtra
import nl.spoonpaco.ninegrid.ui.theme.NgColors
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

private data class Counts(val m: Int, val r: Int, val u: Int, val c: Int, val o: Int, val value: Double) {
    val total get() = m + r + u + c + o
    operator fun plus(x: Counts) = Counts(m + x.m, r + x.r, u + x.u, c + x.c, o + x.o, value + x.value)
    companion object { val ZERO = Counts(0, 0, 0, 0, 0, 0.0) }
}

private fun count(list: List<EntryWithPrint>, currency: String): Counts {
    val real = list.filter { !it.entry.proxy }
    fun n(r: String) = real.filter { it.print?.rarity == r }.sumOf { it.entry.quantity }
    val m = n("mythic"); val r = n("rare"); val u = n("uncommon"); val c = n("common")
    val all = real.sumOf { it.entry.quantity }
    return Counts(m, r, u, c, all - m - r - u - c, real.sumOf { Money.total(it.entry, it.print, currency) })
}

private val LINE_COLORS = listOf(
    NgColors.Amber, Color(0xFF6EC1E4), Color(0xFF3FB37F), Color(0xFFD9412B), Color(0xFF8E6CC2), Color(0xFFD4AF37),
)
private const val MAX_LINES = 6

/** Zoals het tabblad Overzicht in de Sheet, plus het totaal bovenaan, de grafiek en waarde per rarity. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(vm: AppViewModel, onSet: (String) -> Unit = {}, onSets: () -> Unit = {}, onDecks: () -> Unit = {}, onFriend: (String) -> Unit = {}, onShare: () -> Unit = {}, onBoosters: () -> Unit = {}) {
    val boosterList by vm.boosters.collectAsState()
    val all by vm.entries.collectAsState()
    val decks by vm.decks.collectAsState()
    val settings by vm.settings.collectAsState()
    val snaps by vm.snapshots.collectAsState()
    val moments by vm.moments.collectAsState()
    val latest by vm.latestPerKey.collectAsState()
    val cur = settings.currency
    val extra = LocalNgExtra.current
    var choosing by remember { mutableStateOf(false) }
    // Filterpaneel van de grafiek (30 dec, optie 1): wat, € of %, lijnen.
    var chartFilter by remember { mutableStateOf(false) }
    val pieMode = settings.pieMode
    val pieSplit = settings.pieSplit

    // Alleen opnieuw uitrekenen als de kaarten, decks of valuta veranderen.
    val sets = remember(all, cur) {
        all.filter { it.entry.deckId == null }.groupBy { it.print?.setCode ?: "?" }.toSortedMap().map { (k, v) -> k to count(v, cur) }
    }
    val setTotal = remember(sets) { sets.fold(Counts.ZERO) { a, b -> a + b.second } }
    val deckRows = remember(all, decks, cur) {
        val byDeck = all.filter { it.entry.deckId != null }.groupBy { it.entry.deckId }
        decks.map { d -> d.name to count(byDeck[d.id].orEmpty(), cur) }
    }
    val deckTotal = remember(deckRows) { deckRows.fold(Counts.ZERO) { a, b -> a + b.second } }
    val grand = setTotal + deckTotal

    // Namen van alle lijnen die je kunt kiezen.
    val labelTotal = stringResource(R.string.line_total)
    val labelSets = stringResource(R.string.total_sets)
    val labelDecks = stringResource(R.string.total_decks)
    val deckNames = decks.associate { "deck:${it.id}" to it.name }
    fun labelOf(key: String, snapLabel: String?): String = when {
        key == "total" -> labelTotal
        key == "sets" -> labelSets
        key == "decks" -> labelDecks
        key.startsWith("deck:") -> deckNames[key] ?: snapLabel ?: key
        else -> key.removePrefix("set:")
    }
    val latestLabel = remember(latest) { latest.associate { it.key to it.label } }
    val available = (listOf("total", "sets", "decks") + decks.map { "deck:${it.id}" } + sets.map { "set:${it.first}" }).distinct()
    fun setLabel(code: String): String {
        val n = vm.setInfo[code.lowercase()]?.name ?: vm.setInfo[code]?.name
        return if (n.isNullOrBlank()) code else "$code · $n"
    }

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text(stringResource(R.string.overview), fontWeight = FontWeight.Bold)
                    Text(
                        if (settings.lastPriceUpdate > 0) stringResource(R.string.prices_updated_at, nl.spoonpaco.ninegrid.domain.Dates.dateTime(settings.lastPriceUpdate, settings.dateStyle))
                        else stringResource(R.string.prices_from_import),
                        style = MaterialTheme.typography.bodySmall, color = extra.subtle,
                    )
                }
            },
            actions = {
                nl.spoonpaco.ninegrid.ui.components.PrivacyButton(vm)
                nl.spoonpaco.ninegrid.ui.guide.HelpButton("overview")
                IconButton(onClick = { vm.refreshPrices() }, enabled = !vm.busy) { Icon(Icons.Filled.Refresh, stringResource(R.string.update_prices)) }
            },
        )
    }) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            if (vm.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = NgSpace.screen)) }

            // Totaal bovenaan.
            item {
                val totalSnaps = snaps.filter { it.key == "total" }.sortedBy { it.day }
                val monthAgo = LocalDate.now().minusDays(30).toString()
                val base = totalSnaps.lastOrNull { it.day <= monthAgo } ?: totalSnaps.firstOrNull()?.takeIf { it.day < LocalDate.now().toString() }
                val diff = base?.let { grand.value - (if (cur == "USD") it.usd else it.eur) }
                // Alleen bij het openen van Overzicht, en hoogstens één keer per dag (of na een prijsupdate).
                androidx.compose.runtime.LaunchedEffect(cur, settings.lastPriceUpdate) { vm.computePriceChanges(); vm.computeWinner() }
                Panel {
                    Text(stringResource(R.string.total_collection), color = extra.subtle, fontSize = NgText.body)
                    Text(nl.spoonpaco.ninegrid.ui.components.money(grand.value, cur, nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = extra.price, modifier = Modifier.then(nl.spoonpaco.ninegrid.ui.components.privacyMask(nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL)))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(nl.spoonpaco.ninegrid.ui.components.cardsText(grand.total), fontSize = NgText.body)
                        if (diff != null) {
                            val up = diff >= 0
                            Text(
                                "  ·  " + (if (up) "▲ " else "▼ ") + nl.spoonpaco.ninegrid.ui.components.money(kotlin.math.abs(diff), cur, nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL) + " " + stringResource(R.string.since_days, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(base.day), LocalDate.now()).toInt()),
                                fontSize = NgText.body, color = if (up) NgColors.Synced else NgColors.Error, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Koersverschil: alleen door prijzen, niet door kaarten die je toevoegde of wegdeed.
                    Text(stringResource(R.string.price_change_title), fontWeight = FontWeight.Bold, fontSize = NgText.body)
                    if (vm.priceChanges.isEmpty()) {
                        Text(stringResource(R.string.price_change_later), fontSize = NgText.body, color = extra.subtle)
                    } else vm.priceChanges.forEach { pc ->
                        val up = pc.diff >= 0
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                            Text(stringResource(if (pc.days <= 7) R.string.price_change_week else R.string.price_change_month), fontSize = NgText.body, modifier = Modifier.weight(1f))
                            val amount = nl.spoonpaco.ninegrid.ui.components.money(kotlin.math.abs(pc.diff), cur) + String.format(java.util.Locale.getDefault(), " (%+.1f%%)", pc.pct)
                            if (nl.spoonpaco.ninegrid.ui.components.LocalFx.current.on(nl.spoonpaco.ninegrid.domain.FxSet.SHIELDS)) nl.spoonpaco.ninegrid.ui.components.LoyaltyShield((if (up) "+" else "−") + amount, up)
                            else Text((if (up) "▲ " else "▼ ") + amount, fontSize = NgText.body, fontWeight = FontWeight.Bold, color = if (up) NgColors.Synced else NgColors.Error)
                        }
                    }
                    Text(stringResource(R.string.price_change_explain), fontSize = NgText.caption, color = extra.subtle)
                }
            }

            // Top movers, samen met Winner of the Week: bovenaan de grootste beweger als grote kaart (Winner of the Week,
            // Loser of the Week, of of the Day), daaronder de nummers 2 t/m 5 en met Meer de top 20. Op geld, niet op procenten.
            if (vm.moversWeek.isNotEmpty() || vm.moversDay.isNotEmpty()) {
                item {
                    // Stand uit de instellingen: Week/Dag, Stijgers/Dalers en open/dicht blijven bewaard.
                    val view = settings.moversView.split(",")
                    val week = "day" !in view
                    val rising = "down" !in view
                    val open = "open" in view
                    var more by rememberSaveable { mutableStateOf(false) }
                    val source = if (week) vm.moversWeek else vm.moversDay
                    val list = remember(source, rising) { nl.spoonpaco.ninegrid.domain.PriceMovers.top(source, rising, 20) }
                    val P = nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL
                    @androidx.compose.runtime.Composable fun m(v: Double) = nl.spoonpaco.ninegrid.ui.components.money(v, cur, P)
                    fun pct(v: Double) = String.format(java.util.Locale.getDefault(), "%+.0f%%", v)
                    Panel {
                        // Titel met pijltje: tik om in of uit te klappen. Ingeklapt alleen de grote kaart.
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { vm.setMoversView(week, rising, !open); more = false }) {
                            Text((if (rising) "Winner" else "Loser") + " of the " + (if (week) "Week" else "Day"), fontWeight = FontWeight.Bold, color = if (rising) extra.price else NgColors.Error, modifier = Modifier.weight(1f))
                            Text(if (open) "▲" else "▼", color = extra.subtle)
                        }
                        val ds = settings.dateStyle
                        val range = if (week) vm.winnerWeek?.let { it.minusDays(7) to it } else vm.moversDayRange?.let { java.time.LocalDate.parse(it.first) to java.time.LocalDate.parse(it.second) }
                        range?.let { (from, to) -> Text(stringResource(R.string.winner_week, nl.spoonpaco.ninegrid.domain.Dates.date(from, ds), nl.spoonpaco.ninegrid.domain.Dates.date(to, ds)), fontSize = NgText.caption, color = extra.subtle) }
                        if (open) {
                        Spacer(Modifier.height(6.dp))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            SegmentedButton(selected = !week, onClick = { vm.setMoversView(false, rising, open); more = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.movers_day)) }
                            SegmentedButton(selected = week, onClick = { vm.setMoversView(true, rising, open); more = false }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.movers_week)) }
                        }
                        Spacer(Modifier.height(4.dp))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            SegmentedButton(selected = rising, onClick = { vm.setMoversView(week, true, open); more = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.movers_up)) }
                            SegmentedButton(selected = !rising, onClick = { vm.setMoversView(week, false, open); more = false }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.movers_down)) }
                        }
                        }
                        Spacer(Modifier.height(8.dp))
                        val top = list.firstOrNull()
                        if (top == null) {
                            Text(stringResource(if (rising) R.string.movers_none_up else R.string.movers_none_down), fontSize = NgText.body, color = extra.subtle)
                        } else {
                            nl.spoonpaco.ninegrid.ui.components.MoverFrame(rising, settings.moverEffect, playKey = "$week$rising") {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { vm.openCardRequest = top.print.id }) {
                                nl.spoonpaco.ninegrid.ui.components.CardThumb(top.print, vm.images, settings, width = 64)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(top.print.name + if (top.finish != nl.spoonpaco.ninegrid.data.db.Finish.NONFOIL) " (${top.finish})" else "", fontWeight = FontWeight.Bold)
                                    Text("${top.print.setCode} ${top.print.collectorNumber}", fontSize = NgText.body, color = extra.subtle)
                                    Text(m(top.oldUnit) + " → " + m(top.newUnit) + "  (" + pct(top.pct) + ")", fontSize = NgText.body)
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                        if (nl.spoonpaco.ninegrid.ui.components.LocalFx.current.on(nl.spoonpaco.ninegrid.domain.FxSet.SHIELDS)) nl.spoonpaco.ninegrid.ui.components.LoyaltyShield((if (rising) "+" else "−") + m(Math.abs(top.unitGain)), up = rising)
                                        else Text((if (rising) "▲ +" else "▼ −") + m(Math.abs(top.unitGain)), fontSize = NgText.body, fontWeight = FontWeight.Bold, color = if (rising) NgColors.Synced else NgColors.Error)
                                        if (top.quantity > 1) Text("  ·  " + nl.spoonpaco.ninegrid.ui.components.maskCount(stringResource(R.string.winner_copies, top.quantity), top.quantity), fontSize = NgText.body, color = extra.subtle)
                                    }
                                }
                            }
                            }
                            val rest = if (!open) emptyList() else list.drop(1).take(if (more) 19 else 4)
                            rest.forEachIndexed { i, mv ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { vm.openCardRequest = mv.print.id }.padding(top = 8.dp)) {
                                    Text("${i + 2}", fontSize = NgText.caption, color = extra.subtle, modifier = Modifier.width(20.dp))
                                    nl.spoonpaco.ninegrid.ui.components.CardThumb(mv.print, vm.images, settings, width = 32)
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(mv.print.name + if (mv.finish != nl.spoonpaco.ninegrid.data.db.Finish.NONFOIL) " ★" else "", fontSize = NgText.body, maxLines = 1)
                                        Text("${mv.print.setCode} ${mv.print.collectorNumber} · " + m(mv.oldUnit) + " → " + m(mv.newUnit) + (if (mv.quantity > 1) " · ×" + nl.spoonpaco.ninegrid.ui.components.maskCount(mv.quantity.toString(), mv.quantity) else ""), fontSize = NgText.caption, color = extra.subtle, maxLines = 1)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text((if (rising) "+" else "−") + m(Math.abs(mv.unitGain)), fontSize = NgText.body, fontWeight = FontWeight.Bold, color = if (rising) NgColors.Synced else NgColors.Error)
                                        Text(pct(mv.pct), fontSize = NgText.caption, color = extra.subtle)
                                    }
                                }
                            }
                            if (open && list.size > 5) TextButton(onClick = { more = !more }) { Text(stringResource(if (more) R.string.movers_less else R.string.movers_more, minOf(20, list.size))) }
                        }
                    }
                }
            }

            // Boosters: alleen als je er een hebt opgeslagen.
            if (boosterList.isNotEmpty()) item { Panel { nl.spoonpaco.ninegrid.ui.screens.BoostersSummary(vm, onBoosters) } }

            // Ruilen: per vriend hoeveel kaarten jouw decks beter maken. Tik = meteen de ruilmatch.
            item {
                val friends by vm.friends.collectAsState()
                val fp by vm.friendPackages.collectAsState()
                val fc by vm.friendCards.collectAsState()
                androidx.compose.runtime.LaunchedEffect(friends, fp, fc.size, decks, all.size) { vm.computeTradeSummaries() }
                Panel {
                    Text(stringResource(R.string.trade_panel_title), fontWeight = FontWeight.Bold, color = extra.price)
                    if (friends.isEmpty()) {
                        Text(stringResource(R.string.trade_panel_none), fontSize = NgText.body, modifier = Modifier.padding(top = 4.dp))
                        androidx.compose.material3.TextButton(onClick = onShare) { Text(stringResource(R.string.share_title) + " ›") }
                    } else vm.tradeSummaries.forEach { t ->
                        Row(Modifier.fillMaxWidth().clickable { onFriend(t.friend.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(t.friend.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(
                                if (t.cards == 0) stringResource(R.string.trade_panel_nothing)
                                else stringResource(R.string.trade_panel_line, t.cards, Money.format(t.value, cur)),
                                fontSize = NgText.body, color = if (t.cards > 0) NgColors.Synced else extra.subtle,
                            )
                            Text("  ›", color = extra.subtle)
                        }
                    }
                }
            }

            // Grafiek.
            item {
                val ranges = listOf("1D" to 1L, "1W" to 7L, "1M" to 30L, "3M" to 91L, "1Y" to 365L, "ALL" to 0L)
                val dayMs = 24L * 3600 * 1000
                val now = System.currentTimeMillis()
                val zone = java.time.ZoneId.systemDefault()
                fun noon(day: String) = LocalDate.parse(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                val firstMs = (snaps.minOfOrNull { noon(it.day) } ?: now).coerceAtMost(moments.minOfOrNull { it.ts } ?: now)
                val days = ranges.firstOrNull { it.first == settings.chartRange }?.second ?: 91L
                val from = if (days == 0L) firstMs else maxOf(firstMs, now - days * dayMs)
                val byGain = settings.chartMetric == "gain"
                val gainPct = settings.chartGainUnit != "eur"
                val intraday = days in 1..31 && !byGain
                val lines = settings.chartLines.filter { it in available }.ifEmpty { listOf("total") }
                val byValue = settings.chartMetric != "count"
                fun isSheet(sn: Snapshot) = sn.label == nl.spoonpaco.ninegrid.data.ImportWorker.SHEET_LABEL || (sn.key == "total" && sn.usd == 0.0 && sn.eur > 0 && sn.gainEur == null)
                fun pick(eur: Double, usd: Double, count: Int) = if (byValue) (if (cur == "USD") usd else eur) else count.toDouble()
                // Alleen opnieuw uitrekenen als de gegevens of de keuzes veranderen.
                val series = remember(snaps, moments, lines, cur, settings.chartMetric, settings.chartRange, settings.chartGainUnit, latestLabel) { lines.mapIndexed { i, key ->
                    if (byGain) {
                        // Prijsbeweging doorlopend (Mick 30 dec): vanaf de allereerste dag uitgerekend, de periode laat alleen
                        // een stuk zien. In procenten geketend zoals een beurskoers, of in euro opgeteld (keuze in het filter).
                        val dayVals = snaps.filter { it.key == key }.sortedBy { it.day }
                            .map { Triple(noon(it.day), if (cur == "USD") it.usd else it.eur, if (cur == "USD") it.gainUsd else it.gainEur) }
                        val line = nl.spoonpaco.ninegrid.domain.ChartAxis.gainLine(dayVals, gainPct)
                        return@mapIndexed Series(key, labelOf(key, latestLabel[key]), LINE_COLORS[i % LINE_COLORS.size], nl.spoonpaco.ninegrid.domain.ChartAxis.window(line, from))
                    }
                    val sheetUntil = snaps.filter { it.key == key && isSheet(it) }.maxOfOrNull { noon(it.day) }
                    val daily = snaps.filter { it.key == key }.map { noon(it.day) to pick(it.eur, it.usd, it.count) }
                    val pts = if (intraday) {
                        // Alle momenten van binnen de dag, aangevuld met dagstanden voor dagen zonder momenten (bijv. geïmporteerde historie).
                        val ms = moments.filter { it.key == key }.map { it.ts to pick(it.eur, it.usd, it.count) }
                        val momentDays = ms.map { java.time.Instant.ofEpochMilli(it.first).atZone(zone).toLocalDate().toString() }.toSet()
                        ms + snaps.filter { it.key == key && it.day !in momentDays }.map { noon(it.day) to pick(it.eur, it.usd, it.count) }
                    } else daily
                    Series(key, labelOf(key, latestLabel[key]), LINE_COLORS[i % LINE_COLORS.size], pts.filter { it.first >= from }.sortedBy { it.first }, sheetUntil)
                } }
                // Bij Waarde: het aantal kaarten als tweede lijn, met een eigen as rechts (van de eerste lijn in de grafiek).
                val countLabel = stringResource(R.string.chart_count_line)
                val countSeries = remember(snaps, moments, lines, settings.chartMetric, settings.chartRange, settings.chartCount, countLabel) {
                    if (!byValue || byGain || !settings.chartCount) null else {
                        val key = lines.first()
                        val daily = snaps.filter { it.key == key }.map { noon(it.day) to it.count.toDouble() }
                        val pts = if (intraday) {
                            val ms = moments.filter { it.key == key }.map { it.ts to it.count.toDouble() }
                            val momentDays = ms.map { java.time.Instant.ofEpochMilli(it.first).atZone(zone).toLocalDate().toString() }.toSet()
                            ms + snaps.filter { it.key == key && it.day !in momentDays }.map { noon(it.day) to it.count.toDouble() }
                        } else daily
                        Series("count", countLabel, COUNT_LINE_COLOR, pts.filter { it.first >= from }.sortedBy { it.first })
                    }
                }
                Panel {
                    // Titel met wat er getoond wordt en de filterknop (30 dec, optie 1): de rest van de keuzes zit in het filter.
                    val metricLabel = when { byGain -> stringResource(R.string.chart_gain) + " · " + (if (gainPct) "%" else (if (cur == "USD") "$" else "€")); !byValue -> stringResource(R.string.chart_cards); else -> stringResource(R.string.chart_value) }
                    val summary = if (pieMode || lines.size < 2) metricLabel else metricLabel + " · " + stringResource(R.string.chart_lines_n, lines.size)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.chart_title), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        AssistChip(onClick = { chartFilter = true }, label = { Text(summary, maxLines = 1) })
                        IconButton(onClick = { chartFilter = true }) { Icon(Icons.Filled.Tune, stringResource(R.string.chart_filter)) }
                    }
                    Spacer(Modifier.height(6.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(selected = !pieMode, onClick = { vm.setPieMode(false) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.chart_mode_line)) }
                        SegmentedButton(selected = pieMode, onClick = { vm.setPieMode(true) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.chart_mode_pie)) }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (pieMode) {
                        val countMode = settings.chartMetric == "count"
                        val real = all.filter { !it.entry.proxy }
                        fun rv(r: String?) = real.filter { if (r == null) it.print?.rarity !in listOf("mythic", "rare", "uncommon", "common") else it.print?.rarity == r }
                            .sumOf { Money.total(it.entry, it.print, cur) }
                        val rawSlices: List<Slice> = when (pieSplit) {
                            "rarity" -> listOf(
                                Slice("Mythic", if (countMode) grand.m.toDouble() else rv("mythic"), NgColors.Mythic, null),
                                Slice("Rare", if (countMode) grand.r.toDouble() else rv("rare"), NgColors.Rare, null),
                                Slice("Uncommon", if (countMode) grand.u.toDouble() else rv("uncommon"), NgColors.Uncommon, null),
                                Slice("Common", if (countMode) grand.c.toDouble() else rv("common"), NgColors.Common, null),
                                Slice(stringResource(R.string.pie_other), if (countMode) grand.o.toDouble() else rv(null), NgColors.Special, null),
                            )
                            "deck" -> listOf(Slice(stringResource(R.string.pie_loose), if (countMode) setTotal.total.toDouble() else setTotal.value, NgColors.Amber, onSets)) +
                                deckRows.map { (n, c) -> Slice(n, if (countMode) c.total.toDouble() else c.value, NgColors.Amber, onDecks) }
                            else -> sets.map { (code, c) -> Slice(setLabel(code), if (countMode) c.total.toDouble() else c.value, NgColors.Amber, { onSet(code) }) }
                        }
                        val slices = if (pieSplit == "rarity") rawSlices.filter { it.amount > 0 }
                            else pieSlices(rawSlices, 6, stringResource(R.string.pie_other), extra.subtle)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("set" to stringResource(R.string.chart_group_sets), "rarity" to stringResource(R.string.pie_split_rarity), "deck" to stringResource(R.string.decks)).forEach { (k, l) ->
                                FilterChip(selected = pieSplit == k, onClick = { vm.setPieSplit(k) }, label = { Text(l) })
                            }
                            Spacer(Modifier.width(6.dp))
                            FilterChip(selected = !countMode, onClick = { vm.setChartMetric("value") }, label = { Text(stringResource(R.string.chart_value)) })
                            FilterChip(selected = countMode, onClick = { vm.setChartMetric("count") }, label = { Text(stringResource(R.string.chart_cards)) })
                        }
                        Spacer(Modifier.height(8.dp))
                        PieBlock(slices, countMode, cur)
                    } else {
                    if (byGain && series.all { it.points.size < 2 }) {
                        Text(stringResource(R.string.chart_gain_empty), fontSize = NgText.body, color = extra.subtle, modifier = Modifier.padding(vertical = 8.dp))
                    } else if (series.all { it.points.size < 2 }) {
                        Text(stringResource(R.string.chart_empty), fontSize = NgText.body, color = extra.subtle, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    val priv = nl.spoonpaco.ninegrid.ui.components.LocalPrivacy.current
                    val hideMoney = priv.hides(nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL)
                    val hideCounts = priv.hidesCounts
                    // Grafiek in procenten: bij verborgen bedragen blijft de verandering ten opzichte van het begin zichtbaar.
                    val pctBase = series.firstOrNull()?.points?.minByOrNull { it.first }?.second?.takeIf { it > 0.0 }
                    val usePct = hideMoney && priv.percent && byValue && pctBase != null
                    fun pctText(v: Double) = String.format(java.util.Locale.getDefault(), "%+.1f%%", (v / pctBase!! - 1.0) * 100.0)
                    // Prijsbeweging staat al in procenten (geen bedrag, dus ook zichtbaar in de privacymodus).
                    fun gainText(v: Double) = if (gainPct) String.format(java.util.Locale.getDefault(), if (kotlin.math.abs(v) < 10) "%+.2f%%" else "%+.1f%%", v)
                        else if (hideMoney) "••••" else (if (v > 0.005) "+" else if (v < -0.005) "−" else "") + Money.format(kotlin.math.abs(v), cur)
                    fun gainAxis(v: Double, step: Double) = if (gainPct) String.format(java.util.Locale.getDefault(), if (step >= 1) "%+.0f%%" else if (step >= 0.1) "%+.1f%%" else "%+.2f%%", v)
                        else if (hideMoney) "••••" else (if (v > 0.005) "+" else if (v < -0.005) "−" else "") + axisMoney(kotlin.math.abs(v), step, cur)
                    // Wat de periode deed, in één regel boven de grafiek (30 dec).
                    val ch = series.firstOrNull()?.points?.let { nl.spoonpaco.ninegrid.domain.ChartAxis.change(it) }
                    if (ch != null) {
                        val (diff, pct) = ch
                        fun sgn(v: Double) = if (v > 0.0049) "+" else if (v < -0.0049) "−" else "±"
                        val txt = when {
                            byGain && gainPct -> {
                                // Procenten geketend: van stand a naar b is (1+b)/(1+a) − 1.
                                val pts = series.first().points
                                val a = pts.first().second; val b = pts.last().second
                                val p = ((1 + b / 100) / (1 + a / 100) - 1) * 100
                                sgn(p) + String.format(java.util.Locale.getDefault(), "%.2f%%", kotlin.math.abs(p))
                            }
                            byGain -> if (hideMoney) "••••" else sgn(diff) + Money.format(kotlin.math.abs(diff), cur)
                            !byValue -> if (hideCounts) "•••" else sgn(diff) + kotlin.math.abs(diff).toInt() + " " + stringResource(R.string.chart_cards).lowercase()
                            hideMoney -> pct?.let { sgn(it) + String.format(java.util.Locale.getDefault(), "%.1f%%", kotlin.math.abs(it)) } ?: "••••"
                            else -> sgn(diff) + Money.format(kotlin.math.abs(diff), cur) + (pct?.let { " (" + sgn(it) + String.format(java.util.Locale.getDefault(), "%.1f%%", kotlin.math.abs(it)) + ")" } ?: "")
                        }
                        Text(rangeLabel(settings.chartRange) + ": " + txt, fontWeight = FontWeight.Bold, color = if (diff > 0.0049) NgColors.Synced else if (diff < -0.0049) NgColors.Error else MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    // Stipjes bij grote toevoegingen (30 dec): ≥ 20 kaarten op een dag, of een booster; alleen bij Waarde.
                    val markerLabelCards = stringResource(R.string.chart_marker_cards)
                    val markerLabelBooster = stringResource(R.string.chart_marker_booster)
                    val markers = remember(snaps, boosterList, lines, settings.chartMetric, from) {
                        if (!byValue || byGain) emptyList() else {
                            val key = lines.first()
                            val daily = snaps.filter { it.key == key && !isSheet(it) }.sortedBy { it.day }
                            val boostersByDay = boosterList.groupBy { java.time.Instant.ofEpochMilli(it.openedAt).atZone(zone).toLocalDate().toString() }
                            daily.zipWithNext().mapNotNull { (a, b) ->
                                val added = b.count - a.count
                                val bs = if (key == "total") boostersByDay[b.day].orEmpty() else emptyList()
                                if (added < 20 && bs.isEmpty()) null else {
                                    val parts = listOfNotNull(
                                        if (added > 0) markerLabelCards.format(added) else null,
                                        bs.takeIf { it.isNotEmpty() }?.let { l -> markerLabelBooster.format(l.joinToString(", ") { it.setCode.uppercase() }) },
                                    )
                                    noon(b.day) to parts.joinToString(" · ")
                                }
                            }.filter { it.first >= from }
                        }
                    }
                    // Datums langs de tijdlijn: 1D tijden, tot en met 3M dag/maand, langer maand/jaar.
                    val spanDays = (maxOf(now, from + 60_000) - from) / dayMs
                    val axisDate: (Long) -> String = { ms ->
                        when {
                            days == 1L -> nl.spoonpaco.ninegrid.domain.Dates.time(ms, settings.dateStyle)
                            spanDays <= 120 -> nl.spoonpaco.ninegrid.domain.Dates.dayMonth(ms, settings.dateStyle)
                            else -> nl.spoonpaco.ninegrid.domain.Dates.monthYear(ms, settings.dateStyle)
                        }
                    }
                    HistoryChart(
                        series = series, fromDay = from, toDay = maxOf(now, from + 60_000), showTime = days in 1..7,
                        wholeOnly = !byValue,
                        axisDate = axisDate,
                        markers = markers,
                        formatDiff = { a, b ->
                            val d = b - a
                            fun sgn(v: Double) = if (v > 0.0049) "+" else if (v < -0.0049) "−" else "±"
                            when {
                                byGain && gainPct -> ((1 + b / 100) / (1 + a / 100) - 1).times(100).let { p -> sgn(p) + String.format(java.util.Locale.getDefault(), "%.2f%%", kotlin.math.abs(p)) }
                                byGain -> if (hideMoney) "••••" else sgn(d) + Money.format(kotlin.math.abs(d), cur)
                                !byValue -> if (hideCounts) "•••" else sgn(d) + kotlin.math.abs(d).toInt()
                                else -> (if (hideMoney) "" else sgn(d) + Money.format(kotlin.math.abs(d), cur) + " ") + (if (a > 0) "(" + sgn(d) + String.format(java.util.Locale.getDefault(), "%.1f%%", kotlin.math.abs(b / a - 1) * 100) + ")" else "")
                            }
                        },
                        // In het kader het precieze bedrag; langs de as zoveel decimalen als de stap tussen de lijnen vraagt.
                        formatY = { v -> if (byGain) gainText(v) else if (hideMoney && byValue) (if (usePct) pctText(v) else "••••") else if (hideCounts && !byValue && !byGain) "•••" else if (byGain) (if (v > 0.005) "+" else if (v < -0.005) "−" else "") + Money.format(kotlin.math.abs(v), cur) else if (byValue) Money.format(v, cur) else v.toInt().toString() },
                        formatAxis = { v, step -> if (byGain) gainAxis(v, step) else if (hideMoney && byValue) (if (usePct) pctText(v) else "••••") else if (hideCounts && !byValue && !byGain) "•••" else if (byGain) (if (v > 0.005) "+" else if (v < -0.005) "−" else "") + axisMoney(kotlin.math.abs(v), step, cur) else if (byValue) axisMoney(v, step, cur) else v.toInt().toString() },
                        secondary = if (hideCounts) null else countSeries,
                        gapMs = 36L * 3600 * 1000,
                        formatX = { ms, withTime -> if (withTime) nl.spoonpaco.ninegrid.domain.Dates.dateTime(ms, settings.dateStyle) else nl.spoonpaco.ninegrid.domain.Dates.date(ms, settings.dateStyle) },
                        axisColor = MaterialTheme.colorScheme.onSurface, textColor = extra.subtle,
                    )
                    // Waar de groei vandaan komt: prijzen of kaarten erbij/eraf (alleen bij Waarde, eerste lijn, dagen met bekende koers).
                    if (byValue && !byGain && !hideMoney) {
                        val key = lines.first()
                        val split = remember(snaps, key, from, cur) {
                            nl.spoonpaco.ninegrid.domain.Growth.split(
                                snaps.filter { it.key == key && !isSheet(it) && noon(it.day) >= from }.sortedBy { it.day }
                                    .map { (if (cur == "USD") it.usd else it.eur) to (if (cur == "USD") it.gainUsd else it.gainEur) }
                            )
                        }
                        split?.let { sp ->
                            fun sg(v: Double) = (if (v >= 0) "+" else "−") + Money.format(kotlin.math.abs(v), cur)
                            Text(stringResource(R.string.chart_growth_split, sg(sp.total), sg(sp.prices), sg(sp.cards)), fontSize = NgText.body, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (byGain) Text(stringResource(R.string.chart_gain_explain), fontSize = NgText.caption, color = extra.subtle)
                    else if (series.any { s -> s.sheetUntil != null && s.points.any { it.first <= s.sheetUntil } })
                        Text(stringResource(R.string.chart_sheet_note), fontSize = NgText.caption, color = extra.subtle)
                    Spacer(Modifier.height(6.dp))
                    // Onder de grafiek alleen de periode (30 dec, optie 1); wat, € of % en de lijnen zitten in het filter.
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        ranges.forEach { (k, _) ->
                            FilterChip(selected = settings.chartRange == k, onClick = { vm.setChartRange(k) }, label = { Text(rangeLabel(k), maxLines = 1) }, modifier = Modifier.weight(1f))
                        }
                    }
                    // Kleine legenda als er meer dan één lijn is (tik = lijnen kiezen).
                    if (series.size > 1 || countSeries != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState()).clickable { choosing = true }.padding(top = 4.dp)) {
                            (series + listOfNotNull(countSeries)).forEach { s ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(s.color))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.label, fontSize = NgText.caption, color = extra.subtle, maxLines = 1)
                                }
                            }
                        }
                    }
                    }
                }
            }

            // Waarde per rarity.
            item {
                val real = all.filter { !it.entry.proxy }
                fun v(r: String?) = real.filter { if (r == null) it.print?.rarity !in listOf("mythic", "rare", "uncommon", "common") else it.print?.rarity == r }
                    .sumOf { Money.total(it.entry, it.print, cur) }
                val parts = listOf(
                    Triple("M", NgColors.Mythic, v("mythic")), Triple("R", NgColors.Rare, v("rare")),
                    Triple("U", NgColors.Uncommon, v("uncommon")), Triple("C", NgColors.Common, v("common")), Triple("O", NgColors.Special, v(null)),
                )
                val sum = parts.sumOf { it.third }
                Panel {
                    Text(stringResource(R.string.value_per_rarity), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().height(18.dp).clip(NgShape.Normal).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        if (sum > 0) parts.filter { it.third > 0 }.forEach { (_, c, value) ->
                            Box(Modifier.weight((value / sum).toFloat()).fillMaxHeight().background(c))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        parts.forEach { (l, c, value) ->
                            val pct = if (sum > 0) Math.round(value / sum * 100) else 0
                            Text("$l $pct%", color = c, fontWeight = FontWeight.Bold, fontSize = NgText.body)
                        }
                    }
                }
            }

            // Sets en decks, twee regels per rij.
            // Sets: één regel; de lijst zelf staat in een eigen scherm.
            item { SectionTitle(stringResource(R.string.set)) }
            item {
                Row(Modifier.fillMaxWidth().clickable(onClick = onSets).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.sets_title), fontWeight = FontWeight.Bold)
                        Text(
                            androidx.compose.ui.res.pluralStringResource(R.plurals.n_sets, sets.size, sets.size) + " · " +
                                nl.spoonpaco.ninegrid.ui.components.cardsText(setTotal.total),
                            fontSize = NgText.body, color = extra.subtle,
                        )
                    }
                    Text(nl.spoonpaco.ninegrid.ui.components.money(setTotal.value, cur, nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL), fontWeight = FontWeight.Bold, color = extra.price, modifier = Modifier.then(nl.spoonpaco.ninegrid.ui.components.privacyMask(nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL)))
                    Text("  ›", fontWeight = FontWeight.Bold)
                }
            }
            item { SectionTitle(stringResource(R.string.decks)) }
            // Decks: één regel, net als de sets; tik opent het tabblad Decks.
            item {
                Row(Modifier.fillMaxWidth().clickable(onClick = onDecks).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.decks), fontWeight = FontWeight.Bold)
                        Text(
                            androidx.compose.ui.res.pluralStringResource(R.plurals.n_decks, deckRows.size, deckRows.size) + " · " +
                                nl.spoonpaco.ninegrid.ui.components.cardsText(deckTotal.total),
                            fontSize = NgText.body, color = extra.subtle,
                        )
                    }
                    Text(nl.spoonpaco.ninegrid.ui.components.money(deckTotal.value, cur, nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL), fontWeight = FontWeight.Bold, color = extra.price, modifier = Modifier.then(nl.spoonpaco.ninegrid.ui.components.privacyMask(nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL)))
                    Text("  ›", fontWeight = FontWeight.Bold)
                }
            }
            item {
                HorizontalDivider(Modifier.padding(top = 8.dp))
                TwoLineRow(stringResource(R.string.total_collection), grand, cur, bold = true, highlight = true)
                Text(stringResource(R.string.price_explain), fontSize = NgText.body, color = extra.subtle, modifier = Modifier.padding(16.dp))
            }
        }
    }

    if (chartFilter) {
        // Filterpaneel van de grafiek (30 dec): wat je ziet, € of % bij Prijsbeweging, en de lijnen.
        AlertDialog(
            onDismissRequest = { chartFilter = false },
            title = { Text(stringResource(R.string.chart_filter)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.chart_filter_what), fontWeight = FontWeight.Bold)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("value" to R.string.chart_value, "count" to R.string.chart_cards, "gain" to R.string.chart_gain).forEachIndexed { i, (k, r) ->
                            SegmentedButton(selected = settings.chartMetric == k, onClick = { vm.setChartMetric(k) }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(stringResource(r), maxLines = 1) }
                        }
                    }
                    if (settings.chartMetric == "gain" && !settings.pieMode) {
                        Text(stringResource(R.string.chart_filter_unit), fontWeight = FontWeight.Bold)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            SegmentedButton(selected = settings.chartGainUnit != "eur", onClick = { vm.setChartGainUnit("pct") }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.chart_unit_pct)) }
                            SegmentedButton(selected = settings.chartGainUnit == "eur", onClick = { vm.setChartGainUnit("eur") }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.chart_unit_money)) }
                        }
                    }
                    if (!settings.pieMode) TextButton(onClick = { chartFilter = false; choosing = true }) { Text(stringResource(R.string.chart_choose_lines)) }
                }
            },
            confirmButton = { TextButton(onClick = { chartFilter = false }) { Text(stringResource(R.string.done)) } },
        )
    }
    if (choosing) {
        LineChooser(
            totals = listOf("total", "sets", "decks").map { it to labelOf(it, null) },
            deckOptions = decks.map { "deck:${it.id}" }.map { it to labelOf(it, null) },
            setOptions = sets.sortedByDescending { it.second.value }.map { "set:${it.first}" to setLabel(it.first) },
            selected = settings.chartLines.filter { it in available }.ifEmpty { listOf("total") },
            count = settings.chartCount,
            countEnabled = settings.chartMetric != "count" && settings.chartMetric != "gain",
            onDone = { lines, count -> vm.setChartLines(lines); vm.setChartCount(count); choosing = false },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun rangeLabel(k: String) = when (k) {
    "1D" -> stringResource(R.string.range_1d); "1W" -> stringResource(R.string.range_1w)
    "1M" -> stringResource(R.string.range_1m); "3M" -> stringResource(R.string.range_3m)
    "1Y" -> stringResource(R.string.range_1y); else -> stringResource(R.string.range_all)
}

/** Kleur van de lijn met het aantal kaarten (rechter as): licht en koel, zodat hij niet op een waardelijn lijkt. */
private val COUNT_LINE_COLOR = Color(0xFF8FB8DE)

/** Bedrag langs de as: zoveel decimalen als de stap tussen twee hulplijnen nodig heeft. */
private fun axisMoney(v: Double, step: Double, cur: String): String {
    val sym = if (cur == "USD") "$" else "€"
    return when {
        step >= 500 && v >= 10_000 -> "$sym${Math.round(v / 1000)}k"
        step >= 50 && v >= 1_000 -> "$sym" + String.format(java.util.Locale.US, "%.1fk", v / 1000)
        step >= 5 -> "$sym${Math.round(v)}"
        step >= 0.5 -> "$sym" + String.format(java.util.Locale.US, "%.1f", v)
        else -> "$sym" + String.format(java.util.Locale.US, "%.2f", v)
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = LocalNgExtra.current.cardSurface),
        shape = NgShape.Large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) { Column(Modifier.padding(14.dp)) { content() } }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 2.dp))
}

/** Optie A: naam en waarde op de eerste regel, aantallen per rarity klein eronder. */
@Composable
private fun TwoLineRow(name: String, c: Counts, currency: String, bold: Boolean = false, highlight: Boolean = false, onClick: (() -> Unit)? = null) {
    val extra = LocalNgExtra.current
    val base = if (highlight) Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh) else Modifier
    val mod = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(mod.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(nl.spoonpaco.ninegrid.ui.components.money(c.value, currency, nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL), fontWeight = FontWeight.Bold, color = extra.price, modifier = Modifier.then(nl.spoonpaco.ninegrid.ui.components.privacyMask(nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL)))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("M" to c.m to NgColors.Mythic, "R" to c.r to NgColors.Rare, "U" to c.u to NgColors.Uncommon, "C" to c.c to NgColors.Common, "O" to c.o to NgColors.Special)
                .forEach { (lv, col) -> Text("${lv.first} ${lv.second}", color = col, fontSize = NgText.body) }
            Text("· " + nl.spoonpaco.ninegrid.ui.components.cardsText(c.total), fontSize = NgText.body, color = extra.subtle)
        }
    }
}

/**
 * Lijnen kiezen voor de grafiek, met zoeken; hoogstens 6 tegelijk. Bovenin het vakje Aantal kaarten (telt niet mee),
 * dan wat al gekozen was, dan de groepen Totaal, Decks en Sets (Sets ingeklapt; zoeken klapt alles open).
 */
@Composable
private fun LineChooser(
    totals: List<Pair<String, String>>, deckOptions: List<Pair<String, String>>, setOptions: List<Pair<String, String>>,
    selected: List<String>, count: Boolean, countEnabled: Boolean,
    onDone: (List<String>, Boolean) -> Unit, onDismiss: () -> Unit,
) {
    val all = totals + deckOptions + setOptions
    val labels = all.toMap()
    var chosen by remember { mutableStateOf(selected) }
    var countOn by remember { mutableStateOf(count) }
    val first = remember { selected }   // de groep Gekozen blijft staan zoals bij het openen, zodat de lijst niet springt
    var q by remember { mutableStateOf("") }
    var warn by remember { mutableStateOf(false) }
    var setsOpen by remember { mutableStateOf(false) }
    var decksOpen by remember { mutableStateOf(true) }
    val searching = q.isNotBlank()
    fun match(o: Pair<String, String>) = !searching || o.second.contains(q.trim(), ignoreCase = true)
    fun toggle(key: String) {
        if (key in chosen) { chosen = chosen - key; warn = false }
        else if (chosen.size >= MAX_LINES) warn = true
        else chosen = chosen + key
    }
    @Composable
    fun LineRow(key: String, label: String) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { toggle(key) }) {
            Checkbox(checked = key in chosen, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    @Composable
    fun Header(title: String, n: Int, open: Boolean?, onTap: () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(enabled = open != null, onClick = onTap).padding(top = 10.dp, bottom = 2.dp)) {
            Text("$title ($n)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            if (open != null) Text(if (open) "▾" else "▸", color = MaterialTheme.colorScheme.primary)
        }
    }
    val rest = all.filter { it.first !in first }
    val restTotals = totals.filter { it in rest && match(it) }
    val restDecks = deckOptions.filter { it in rest && match(it) }
    val restSets = setOptions.filter { it in rest && match(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chart_choose_lines)) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, singleLine = true, leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text(stringResource(R.string.search_hint)) })
                if (warn) Text(stringResource(R.string.chart_max_lines, MAX_LINES), color = NgColors.Error, fontSize = NgText.body)
                LazyColumn(Modifier.height(360.dp)) {
                    if (!searching) item(key = "count") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(enabled = countEnabled) { countOn = !countOn }.padding(top = 6.dp)) {
                            Checkbox(checked = countOn && countEnabled, onCheckedChange = null, enabled = countEnabled)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(stringResource(R.string.chart_count_line), color = if (countEnabled) MaterialTheme.colorScheme.onSurface else LocalNgExtra.current.subtle)
                                if (!countEnabled) Text(stringResource(R.string.chart_count_only_value), fontSize = NgText.caption, color = LocalNgExtra.current.subtle)
                            }
                        }
                    }
                    val firstShown = first.mapNotNull { k -> labels[k]?.let { k to it } }.filter { match(it) }
                    if (firstShown.isNotEmpty()) {
                        item(key = "h:chosen") { Header(stringResource(R.string.chart_group_chosen), firstShown.size, null) {} }
                        items(firstShown, key = { "c:" + it.first }) { (k, l) -> LineRow(k, l) }
                    }
                    if (restTotals.isNotEmpty()) {
                        item(key = "h:totals") { Header(stringResource(R.string.chart_group_totals), restTotals.size, null) {} }
                        items(restTotals, key = { "t:" + it.first }) { (k, l) -> LineRow(k, l) }
                    }
                    if (restDecks.isNotEmpty()) {
                        val open = searching || decksOpen
                        item(key = "h:decks") { Header(stringResource(R.string.decks), restDecks.size, if (searching) null else open) { decksOpen = !decksOpen } }
                        if (open) items(restDecks, key = { "d:" + it.first }) { (k, l) -> LineRow(k, l) }
                    }
                    if (restSets.isNotEmpty()) {
                        val open = searching || setsOpen
                        item(key = "h:sets") { Header(stringResource(R.string.chart_group_sets), restSets.size, if (searching) null else open) { setsOpen = !setsOpen } }
                        if (open) items(restSets, key = { "s:" + it.first }) { (k, l) -> LineRow(k, l) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(chosen.ifEmpty { listOf("total") }, countOn) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private data class Slice(val label: String, val amount: Double, val color: Color, val onTap: (() -> Unit)?)

/** De [max] grootste plakken, de rest samen als "Overig"; plakken zonder waarde vallen weg. Kleuren van de grote komen uit LINE_COLORS en daarna uit een vaste reeks. */
private fun pieSlices(all: List<Slice>, max: Int, otherLabel: String, otherColor: Color): List<Slice> {
    val sorted = all.filter { it.amount > 0 }.sortedByDescending { it.amount }
    val palette = LINE_COLORS + listOf(Color(0xFF5B8DEF), Color(0xFFE08AB4), Color(0xFF9AA5B1))
    val top = sorted.take(max).mapIndexed { i, sl -> sl.copy(color = palette[i % palette.size]) }
    val rest = sorted.drop(max)
    return if (rest.isEmpty()) top else top + Slice(otherLabel, rest.sumOf { it.amount }, otherColor, null)
}

/** Taart met legenda: kleurstip, naam, percentage en bedrag (of aantal). Tik op een regel gaat naar die set of dat deck. */
@Composable
private fun PieBlock(slices: List<Slice>, byCount: Boolean, currency: String) {
    val extra = LocalNgExtra.current
    val sum = slices.sumOf { it.amount }
    if (sum <= 0) {
        Text(stringResource(R.string.pie_empty), fontSize = NgText.body, color = extra.subtle, modifier = Modifier.padding(vertical = 8.dp))
        return
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(170.dp)) {
            var start = -90f
            slices.forEach { sl ->
                val sweep = (sl.amount / sum * 360.0).toFloat()
                drawArc(sl.color, start, sweep, useCenter = true)
                drawArc(track, start, sweep, useCenter = true, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                start += sweep
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    slices.forEach { sl ->
        val pct = Math.round(sl.amount / sum * 100)
        Row(
            Modifier.fillMaxWidth().then(if (sl.onTap != null) Modifier.clickable { sl.onTap?.invoke() } else Modifier).padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(sl.color))
            Spacer(Modifier.width(8.dp))
            Text(sl.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("$pct%", color = extra.subtle, fontSize = NgText.body)
            Spacer(Modifier.width(10.dp))
            if (byCount) Text(nl.spoonpaco.ninegrid.ui.components.countStr(sl.amount.toInt()), fontWeight = FontWeight.Bold)
            else Text(nl.spoonpaco.ninegrid.ui.components.money(sl.amount, currency, nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL), fontWeight = FontWeight.Bold, color = extra.price, modifier = Modifier.then(nl.spoonpaco.ninegrid.ui.components.privacyMask(nl.spoonpaco.ninegrid.ui.components.PrivacyKind.TOTAL)))
        }
    }
}
