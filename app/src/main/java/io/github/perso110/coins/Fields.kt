package io.github.perso110.coins

import org.json.JSONObject

data class Field(val key: String, val label: String, val hint: String, val help: String)

val FIELDS = listOf(
    Field("name", "Name", "Enter the coin's name", "What you call this coin, e.g. 1 Rupee Gandhi Centenary."),
    Field("denomination", "Denomination", "Unit printed on the coin", "For example 1 Rupee, 50 Paise or Quarter Dollar."),
    Field("currency", "Currency", "Which currency", "For example INR, USD or EUR."),
    Field("country", "Country", "Which country", "The country or empire that issued it."),
    Field("authority", "Issuing authority", "Who issued it", "A government, bank or ruler."),
    Field("year", "Mint year", "Which year it was made", "The year struck on the coin, not the year you got it."),
    Field("acquired", "Acquisition date", "When you got it", "For example 2026-12-26."),
    Field("faceValue", "Face value", "Value written on it", "The nominal value printed on the coin."),
    Field("value", "Estimated value now", "What you think it is worth", "Your own estimate with currency, e.g. 250 INR."),
    Field("valueDate", "Estimate date", "When you estimated it", "Values change, so note the date."),
    Field("paid", "Value when acquired", "What it cost then", "Price paid or value at the time, with currency."),
    Field("material", "Materials", "Metal or alloy", "Separate several with commas, e.g. copper, nickel."),
    Field("weight", "Weight", "How heavy, with unit", "For example 6 g or 0.2 oz. Add notes if useful."),
    Field("diameter", "Diameter", "Width across, with unit", "For example 25 mm."),
    Field("thickness", "Thickness", "Edge thickness, with unit", "For example 1.8 mm."),
    Field("condition", "Condition", "How worn it is", "For example Poor, Fine, Very Fine or Uncirculated."),
    Field("mintMark", "Mint mark", "Mint symbol or letter", "A small mark showing where it was struck."),
    Field("rarity", "Rarity", "How rare", "For example Common, Scarce or Rare."),
    Field("quantity", "Quantity", "How many you have", "Number of identical pieces."),
    Field("source", "Purchase source", "Where you got it", "Shop, person, website or gift."),
    Field("catalog", "Catalog number", "Reference number", "For example a KM# number."),
    Field("category", "Category", "Type of coin", "For example Commemorative or Circulation."),
    Field("album", "Album", "Which album or box", "Where this coin is grouped or kept."),
    Field("tags", "Tags", "Words to find it by", "Separate with commas, e.g. gift, silver."),
    Field("notes", "Notes", "Anything else", "Story, history or other details."),
    Field("links", "Reference links", "Web links", "One link per line."),
    Field("custom", "Custom fields", "Your own details", "One per line, e.g. Ruler: George VI."),
)

/** A lone dash marks a field as not applicable. A dash inside text is normal. */
fun isSkipped(value: String) = value.trim() == "-"

fun Coin.get(key: String): String = when (key) {
    "name" -> name
    "denomination" -> denomination
    "currency" -> currency
    "country" -> country
    "year" -> year
    "notes" -> notes
    else -> JSONObject(extra).optString(key)
}

fun Coin.set(key: String, value: String): Coin = when (key) {
    "name" -> copy(name = value)
    "denomination" -> copy(denomination = value)
    "currency" -> copy(currency = value)
    "country" -> copy(country = value)
    "year" -> copy(year = value)
    "notes" -> copy(notes = value)
    else -> copy(extra = JSONObject(extra).put(key, value).toString())
}

/** Value to show or search; skipped fields count as empty. */
fun Coin.text(key: String) = get(key).let { if (isSkipped(it)) "" else it }

fun Coin.imagePaths() = listOf(frontOriginal, frontCrop, backOriginal, backCrop, get("extra1"), get("extra2"))
    .filter { it.isNotEmpty() }
