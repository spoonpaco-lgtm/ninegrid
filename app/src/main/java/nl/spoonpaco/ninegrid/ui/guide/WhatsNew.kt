package nl.spoonpaco.ninegrid.ui.guide

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.spoonpaco.ninegrid.BuildConfig
import nl.spoonpaco.ninegrid.R

/** De nieuwe punten van deze versie, elk met het hoofdstuk van de handleiding waar het staat. */
object WhatsNew {
    data class Item(val text: String, val chapter: String?)

    fun items(dutch: Boolean): List<Item> = if (dutch) NL else EN

    private val NL = listOf(
        Item("Grafiek: Prijsbeweging loopt door (niet steeds vanaf 0), in procenten of geld; minder knopjes met een filter; ronde stappen en datums langs de assen; wat de periode deed bovenaan; meetlat door te slepen; stipjes bij grote toevoegingen.", "overview"),
        Item("Grafiek Prijsbeweging in procenten, zoals een beurskoers. Bij 1 dag zie je nu de beweging van vandaag in plaats van altijd 0.", "overview"),
        Item("Top movers: Winner en Loser of the Week/Day rekenen nu per exemplaar. Een kaart die €6 steeg staat boven vier stuks die elk €2 stegen; hoeveel je er hebt staat klein ernaast.", "overview"),
        Item("Scanner: oude kaarten (zoals M13 en RTR) zonder ingevulde set worden vaker groen: het nummer achter \"LLC\" onderaan telt nu mee. Ook een setcode als \"MHI\" wordt herkend als MH1.", "add"),
        Item("Scannen: je ziet nu het hele camerabeeld. Houd de telefoon dichterbij tot het blad het kader vult: de kleine set en het nummer onderaan worden beter gelezen.", "add"),
        Item("De combodatabase is nog kleiner, en blijft bruikbaar terwijl hij wordt bijgewerkt.", "check"),
        Item("Scanner: kiest vaker de juiste print (gewoon, showcase, borderless) op het plaatje, en herkent half gelezen namen. Altijd oranje, dus even controleren.", "add"),
        Item("De combodatabase is veel kleiner en sneller ingelezen. De oude wordt vanzelf vervangen op wifi.", "check"),
        Item("Combo's in je collectie: compleet, één kaart te weinig, en welke kaart de meeste combo's afmaakt. Eén keer downloaden, daarna offline en altijd actueel. Te vinden onder Collectie, de ∞-knop bovenin.", "add"),
        Item("Combo's per deck werken nu direct en zonder internet (met de combodatabase).", "check"),
        Item("Het scherm blijft aan tijdens het scannen, tot 5 minuten zonder gebruik.", "settings"),
        Item("Scanner kiest de juiste print beter: zonder ingevulde set vergelijkt hij alle prints met die naam met wat onderaan de kaart staat (nummer, set, zeldzaamheid, jaar). Offline en sneller.", "add"),
        Item("Nummers onderaan worden vaker goed gelezen, en Art Series-kaarten en tokens worden nooit meer gekozen.", "check"),
        Item("Ontwikkelaar: Scanrapporten verzamelen. Scan bijvoorbeeld 20 losse kaarten en deel alle foto's en rapporten in één keer als zip, klaar voor de testset.", "settings"),
        Item("Testset draaien test nu ook losse kaarten (map losse-kaarten), met een eigen blok in de uitslag. En het scanrapport van een losse kaart laat weer zien wat de app vond.", "add"),
        Item("Boosters: tik op een booster om te zien wat erin zat, met de hit bovenaan, als lijst of als plaatjes. Wissen kan per booster, meerdere tegelijk (lang indrukken), per box of alles, met of zonder de kaarten uit je collectie, en terug te draaien.", "add"),
        Item("Filteren en sorteren in één paneel, met een nieuw filter Prijs per stuk (< € 1, € 1–5, € 5–20, > € 20 of zelf invullen) en sorteren in twee richtingen. Zo kan Nieuwste eerst samen met prijs > € 5. Combinaties bewaar je onder een eigen naam.", "add"),
        Item("Onder de grafiek Waarde: hoeveel van de groei door prijzen kwam en hoeveel door kaarten erbij of eraf. In de handleiding staat wanneer een nieuwe kaart waar meetelt.", "add"),
        Item("Herkennen op het plaatje: naast de tekst kijkt de scanner nu naar het plaatje, binnen de set die je invult. Splitkaarten, een verkeerd gelezen nummer of een kaart zonder leesbare naam worden zo vaker gevonden. Het plaatje maakt nooit groen en overschrijft nooit een gelezen naam: wat het vindt is oranje, en ziet het een andere kaart dan de tekst, dan wordt groen oranje.", "add"),
        Item("Werkt offline: per set maakt de app één keer vingerafdrukken uit de Scryfall-plaatjes (een paar honderd kB). Met Sets vooraf downloaden (Instellingen → Scannen) zet je ze klaar voor je hele collectie; een set die je bij het scannen invult, komt er vanzelf bij.", "settings"),
        Item("Kaart voor kaart: de app kijkt mee met de camera en vult wat de foto mist (set of nummer) aan met wat meerdere beelden van dezelfde kaart lazen.", "add"),
        Item("Controlescherm: is er iets te controleren, dan staan de zekere kaarten ingeklapt. Tik op Zeker om ze te zien; ze worden gewoon opgeslagen.", "add"),
    )

    private val EN = listOf(
        Item("Chart: Price movement runs on (no longer from 0 each time), in percent or money; fewer buttons with a filter; round steps and dates on the axes; what the period did on top; a ruler by dragging; dots for big additions.", "overview"),
        Item("Price movement chart in percent, like a share price. With 1 day you now see today's movement instead of always 0.", "overview"),
        Item("Top movers: Winner and Loser of the Week/Day now count per copy. A card that rose €6 ranks above four copies that each rose €2; how many you own is shown small next to it.", "overview"),
        Item("Scanner: old cards (like M13 and RTR) without a set filled in turn green more often: the number after \"LLC\" at the bottom now counts. A set code read as \"MHI\" is recognised as MH1.", "add"),
        Item("Scanning: you now see the whole camera picture. Hold the phone closer until the page fills the frame: the small set and number at the bottom are read better.", "add"),
        Item("The combo database is even smaller, and stays usable while it updates.", "check"),
        Item("Scanner: picks the right print (regular, showcase, borderless) from the picture more often, and recognises half-read names. Always orange, so check it.", "add"),
        Item("The combo database is much smaller and reads in faster. The old one is replaced automatically on wifi.", "check"),
        Item("Combos in your collection: complete, one card short, and which card completes the most combos. Download once, then offline and always up to date. Find it under Collection, the ∞ button at the top.", "add"),
        Item("Deck combos now work instantly and without internet (with the combo database).", "check"),
        Item("The screen stays on while scanning, until 5 minutes without use.", "settings"),
        Item("The scanner picks the right print better: without a set filled in, it compares every print with that name to what is printed at the bottom of the card (number, set, rarity, year). Offline and faster.", "add"),
        Item("Numbers at the bottom are read correctly more often, and Art Series cards and tokens are never picked anymore.", "check"),
        Item("Developer: Collect scan reports. Scan for example 20 single cards and share all photos and reports at once as a zip, ready for the testset.", "settings"),
        Item("Run testset now also tests single cards (folder losse-kaarten), with its own block in the result. And the scan report of a single card shows again what the app found.", "add"),
        Item("Boosters: tap a booster to see what was in it, with the hit on top, as a list or as images. Delete one booster, several at once (long-press), a box or all, with or without the cards from your collection, and undo it.", "add"),
        Item("Filter and sort in one panel, with a new Price per card filter (< € 1, € 1–5, € 5–20, > € 20 or your own) and sorting both ways. So Newest first works together with price > € 5. Save combinations under your own name.", "add"),
        Item("Under the Value chart: how much of the growth came from prices and how much from cards added or removed. The guide explains when a new card counts where.", "add"),
        Item("Recognise by picture: besides the text, the scanner now looks at the picture, within the set you enter. Split cards, a misread number or a card without a readable name are found more often. The picture never makes a card green and never overrides a read name: what it finds is orange, and if it sees a different card than the text, green turns orange.", "add"),
        Item("Works offline: per set the app makes fingerprints once from the Scryfall images (a few hundred kB). Download sets in advance (Settings → Scanning) prepares them for your whole collection; a set you enter while scanning is added by itself.", "settings"),
        Item("Card by card: the app watches the camera and fills in what the photo missed (set or number) with what several frames of the same card read.", "add"),
        Item("Review screen: when there is something to check, the sure cards are folded away. Tap Sure to see them; they are saved as usual.", "add"),
    )
}

@Composable
fun WhatsNewDialog(onChapter: (String) -> Unit, onDismiss: () -> Unit) {
    val dutch = LocalConfiguration.current.locales[0].language == "nl"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.whats_new) + " · " + BuildConfig.VERSION_NAME + " – " + BuildConfig.CODENAME) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                WhatsNew.items(dutch).forEach { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text("•  ", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(item.text, fontSize = 14.sp)
                            item.chapter?.let { ch ->
                                Text(
                                    stringResource(R.string.whats_new_more), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onDismiss(); onChapter(ch) }.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
                Text(stringResource(R.string.whats_new_later), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}
