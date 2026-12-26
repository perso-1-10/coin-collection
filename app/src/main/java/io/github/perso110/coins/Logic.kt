package io.github.perso110.coins

val SORTS = listOf("Newest", "Oldest", "Name", "Year", "Value", "Face value", "Country", "Material")

fun number(text: String) = Regex("\\d+(\\.\\d+)?").find(text.replace(",", ""))?.value?.toDoubleOrNull()

/** Missing values always go last, in either direction. */
fun sortCoins(coins: List<Coin>, sort: String, reverse: Boolean): List<Coin> {
    fun <T : Comparable<T>> by(key: (Coin) -> T?): List<Coin> {
        val (known, unknown) = coins.partition { key(it) != null }
        val sorted = known.sortedBy { key(it)!! }
        return (if (reverse) sorted.reversed() else sorted) + unknown
    }
    fun text(field: String) = by { it.text(field).lowercase().ifBlank { null } }
    return when (sort) {
        "Oldest" -> by { it.createdAt }
        "Name" -> text("name")
        "Country" -> text("country")
        "Material" -> text("material")
        "Year" -> by { number(it.text("year")) }
        "Value" -> by { number(it.text("value")) }
        "Face value" -> by { number(it.text("faceValue")) }
        else -> by { -it.createdAt }
    }
}

/** Totals estimated values per currency code written in the value, e.g. "250 INR". */
fun totals(values: List<Pair<String, Int>>): Map<String, Double> {
    val result = sortedMapOf<String, Double>()
    values.forEach { (text, quantity) ->
        val amount = number(text) ?: return@forEach
        val currency = Regex("[A-Za-z]{3}|[₹$€£¥]").find(text)?.value?.uppercase() ?: "no currency"
        result[currency] = (result[currency] ?: 0.0) + amount * quantity
    }
    return result
}

/** Quotes a CSV cell and stops spreadsheets running it as a formula. */
fun csvCell(value: String): String {
    val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}
