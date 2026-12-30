# NineGrid – features

*Nederlands: [FEATURES.nl.md](FEATURES.nl.md)*

Current version: **0.9.20 – Kiora**. Every version is named after a planeswalker.

## What makes NineGrid different

- **A whole binder page in one photo, with its place.** Nine cards per photo, and every card is filed at its binder, page and slot straight away.
- **Undo everything.** Every change can be reverted, even a whole import or a whole deck.
- **Price movement separate from what you add.** The chart shows how much your collection rose or fell because of prices, not because you bought more cards, running on from your first price day, in percent (like a share price) or money. Round axis steps, dates, a ruler and dots for big additions.
- **A trade match based on your decks.** Not just "you want X, they have X": NineGrid works out which of a friend's cards actually improve your decks, and the other way round, with prices.
- **Sharing without an account.** A small file by WhatsApp or e-mail is enough; exports from other apps work too, for friends without NineGrid.
- **Deck suggestions from your own collection.** What to add and what to cut, based on what the deck lacks, with your own rules (tribe, maximum bracket, splash). You review every swap first.
- **Everything about a deck on your phone.** Bracket, combos and almost-combos (with where the missing card is: in your collection, at a friend or on your wishlist), land advice based on your curve, and a sample hand.
- **Your binder as it really is.** A 3×3 page view with every card in its slot; tap an empty slot to scan exactly that card.
- **Track boosters.** What you paid versus what came out, also without bulk, per box and per set.
- **Privacy mode with your fingerprint.** Amounts hidden from whoever picks up your phone, in a style of your choice, and only visible again with your fingerprint.
- **Privacy mode: more control.** Choose what is hidden (everything, totals or card prices), chart in percentages, hide counts, notifications without amounts, and hide only expensive cards.
- **More privacy styles, extra app icons and widgets.** Toxic, Lightning, Fog, Pixelized, Countered and Small seal; nine extra app icons in three sets; widgets for value, Winner of the Week, card of the day, alerts, wishlist and scanning.
- **AI with your own key.** Choose from eight services; every AI result is checked at Scryfall before it reaches your collection.
- **Free, no limits, no account.** No caps on decks or exports, no subscription, no tracking. Your collection lives on your own phone.

## Adding cards
- **Scan a binder page of 9 cards** in one photo, or **one card at a time** with automatic capture. Text recognition runs on your phone.
- Reads name, set and collector number, including **foreign-language cards** (the printed name is checked, the English print supplies the price).
- **Set field**: fill in the set of a page for much more reliable recognition; remembered for the next scan.
- **Recognise by picture**: with a set entered, the scanner looks at the picture besides the text (image model on the phone, fingerprints per set, then offline). Helps with split cards, misread numbers and unreadable names; never makes a card green. **Download sets in advance** prepares the fingerprints for your whole collection.
- **Card-by-card voting**: what the photo misses (set, number) is filled in with what several camera frames of the same card read.
- **Review screen**: when there is something to check, the sure cards are folded away.
- **Print picker**: without a set, the scanner picks the print from what is printed at the bottom of the card (offline), also on old cards with the number after "LLC" (like 10/249).
- **Collect scan reports** (Developer): share many scans in one zip; **testset for single cards**.
- **Filter and sort in one panel**: **Price per card** filter, sorting both ways, **save combinations** under a name.
- **Booster screen**: see what was in a booster; **delete** boosters (one, several, per box or all), with or without the cards, undoable.
- **Foil doubt in blue**: a card that is sure but may be a foil (star ★ read) is blue, so orange stays for real card checks. Single-card scanning shows the last three cards with a +1 tap and saves straight away when all are sure.
- **Scan into a deck** from the deck screen (Add → Scan), with one choice for taking cards from your collection.
- **Foil per slot**: tap the small grid of the last photo (with ✦), then tap a slot (or All foil). If the scanner reads the **foil star ★**, the card is already set to foil (blue: one tap confirms).
- **Steady frame**: the frame doesn't move after a photo; discard a failed scan with 🗑 (with Restore).
- Result in colour (● found, ● to check), with a **Check** button showing how many need a look.
- **Review screen**: your photo next to the found card, search a card yourself, quantity, foil, language, condition, proxy.
- **Paste a list** in Moxfield / Arena style: `1 Edgar Markov (INR) 328`, `*F*` foil, `*E*` etched, Commander / Deck / Sideboard.
- **Import** your MTG Collection Sheet (Excel) or exports from Moxfield, Archidekt, ManaBox, Deckbox, Dragon Shield, TCGplayer, Delver Lens and Helvault. Runs in the background and resumes after a restart.
- Optional **offline card database** (all ~110,000 cards): scan and look up without internet, much faster imports.

## Collection
- **Swipe on the card screen** to the next or previous card of your list; a **NEW label** on recently added cards (you choose how long), with filter and sort.
- Switch **My collection | All cards | Wishlist**.
- Search, **filter** (rarity, colour, type, foil, Game Changers, binder, also in decks, rules text) and **sort** (set, name, price, by binder); filters are remembered.
- **All cards**: search every Magic card (offline database or Scryfall), with a label for what you already have and the filter "Only what I don't have".
- **Wishlist**: any or an exact print (chosen from the list of prints), foil only, quantity; ticked off when you scan; tap = card screen, ✎ = edit, Bought in one tap; paste a list.
- **Price alert** on the wishlist: target ready at −10%, one notification a day, the cheapest print when any print will do.
- **Page view** per binder: 3×3 that always fits on one screen, with foil, stacks and empty slots; all pages on one screen; long press to move.
- **Card screen**: the card large (full screen with one tap, foil shine when tilting), normal and foil price, legality per format, which friends have it, links to Scryfall and Cardmarket / TCGplayer.
- **Choose a print**: Other prints › shows all prints of a card with image, year, price per finish, cheapest and ✓ at the current one (sort by newest or cheapest). Change the print of a copy or split part of a stack (for example 1 of 3 foil), keeping its location; **+ Add copy** with finish, quantity and location in one go.
- **Locations**: binder, page and slot per card.
- **Sets screen**: completeness per set and per rarity, a Complete stamp, missing cards, variants; **Completionist** (checkbox with ⓘ) counts only cards in binders, not in decks. Set screen with a header card, a Missing | I have switch, and per card ♡ and + or where it is.

## Decks
- **Change the commander** (replace or add a second one), and combos shown as **small cards**.
- Decks per format (Commander, Modern, Pioneer, Standard, Legacy, Pauper, Casual) with **legality check**.
- **Deck screen**: banner with your commander's art, cards per type (fold open and shut, sort by mana, name or price), mana costs on every row, GC label for Game Changers, search in the deck.
- **Commander bracket estimate**: game changers, mass land denial, extra turns, tutors and two-card combos.
- **Statistics**: mana curve with a verdict per deck type and **land advice** (Frank Karsten's formula), colours in costs versus lands, odds of 2–4 lands with **Draw 7** (sample hand with mulligan), card types.
- **Combos in your collection** (Collection): complete, almost (1 card missing) and best buy, grouped by what they do, with filters (colours, format, all cards free, 2 cards, price). Download the Commander Spellbook combo database once, then offline and always up to date.
- **Combos** via Commander Spellbook: combos in the deck, influence on the bracket, almost-combos with an action per status (In deck, Trade match, On wishlist). Shows when the deck changed since the last search.
- **Suggestions** from your own collection: roles as bars with targets per deck type (automatic, or your choice), tick cards for a role yourself, what to add, better lands, what to cut, and **At friends**. Review every swap before it happens. The blocks fold and unfold and explain what they are.
- **Legal** or **Banned** stamp.
- Scanning or pasting into a deck: cards that are **banned** or **outside the colours** of the commander are orange on the review screen right away.
- Fill a deck from your collection; cards move, nothing is counted twice.

## Overview and prices
- Prices from **Cardmarket (EUR)** or **TCGplayer (USD)** via Scryfall, refreshed daily in the background.
- **Value over time** from day one, per line: total, sets, decks, a single deck or set; also the **price movement** without additions and removals. The axis follows the values (small changes show) and the number of cards runs along as a second line.
- A **Line | Pie** switch at the chart: how things are divided right now by set, rarity or deck. On the card screen a collapsible **Price history** block per card.
- **Top movers**: your biggest risers and fallers per day or week, by money per copy (Winner and Loser of the Week on top, with a glow-and-blood or stamp effect).
- **Breakout** alert: a card you own rises at least €3 and 25% in a day.
- Alert on a **ban or reprint**: a card you own is banned, restricted or allowed again in a format of your decks, or comes out again in a new set (already during spoilers), with what you have and what it is worth.
- Price movements as loyalty shields (▲ +6 / ▼ −3).
- **Boosters**: per booster paid, out, profit or loss (also without bulk) and the hit; boxes; average per set, value then and now.

## Share and trade
- **Share your collection as a small file** (WhatsApp, e-mail …) under your own name; choose everything, the loose collection, binders, sets or decks. No prices and no proxies are sent.
- **Share a deck by QR code**: the other phone scans it and gets the deck in the review screen; a commander deck fits in one code, nothing goes over the internet.
- **Export to Moxfield, Archidekt and Cardmarket**: a deck as a list in the site's own format (copied, site opens), the collection as a Moxfield CSV, the wishlist as a Cardmarket list.
- **Collections of others** per person, view only. Sending again replaces the old version. Also exports from other apps, for friends without NineGrid.
- **Trade match**: which of their cards improve your decks and the other way round, with prices; tick cards to see whether a trade is about even. Wishlists come along: what the other has from your wishlist is at the top.
- Trading is visible everywhere: a **Trade** block on Overview, **At friends** in deck suggestions, **Also at: Jan ×2** on the card screen.

## AI help (optional, off by default)
- Your own key for Google Gemini (free tier), Claude, OpenAI, DeepSeek, Mistral, OpenRouter, Groq or a custom address.
- Reads only doubtful slots when scanning; every result is checked at Scryfall. AI label per slot: busy, done or failed (with the reason).
- Deck suggestions from your collection or beyond ("Consider buying"), checked for colours, format and bracket.
- Clear error messages and quiet retries when a service is busy; daily maximum. The key is stored encrypted on the phone and not in the backup.

## Safety and comfort
- **Change log with undo**: every change, also a whole import or a whole deck, can be undone.
- **Backup** by hand or weekly to a folder of your choice; restore on a new phone, everything or separate parts, with a summary of what is inside; CSV export.
- **Update from the app**: daily check, background download (wifi by default), one tap to install.
- **Privacy mode**: all amounts hidden except in the trade match; turning off, peeking, backup and export only with your fingerprint; styles Completed, Seal, Small seal, Shadow, Toxic, Lightning, Fog, Pixelized, Countered and Dots.
- Settings in eight groups; date and time format of your choice; day and night (sun and moon); **guild colours**; Magic effects (foil shine when tilting, exile, stamps, shields, Winner and Loser, animated privacy styles) can be turned off together or one by one; English and Dutch. Back-up and export has its own screen on More.
- The backup is complete: cards, decks and deck rules, history, wishlist and price alerts, boosters, friends, change log and settings (not: AI key, offline database, images).
- **Guide** in the app with search, a ? on every screen, and **What's new** after an update.

## Planned
Plans, not promises. See the release notes for what actually shipped.

**Later**
- Sell alert, year in review, widget

**1.0**
- Google Sheet sync

## Privacy
No account, no tracking, no ads. Card names and numbers go to Scryfall; deck card names go to Commander Spellbook when you search for combos. Photos stay on the phone, unless you turn on AI help: then only the crop of a doubtful slot goes to the AI service you chose.
- Developer → Run test set: the real scanner reads a folder of test sheets (photo + expected result) on the phone and reports right/wrong per slot.
