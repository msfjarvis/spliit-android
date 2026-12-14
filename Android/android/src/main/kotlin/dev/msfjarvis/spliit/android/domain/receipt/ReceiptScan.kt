/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.domain.receipt

import java.math.BigDecimal
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale

/** Independently parsed receipt fields; missing fields are a normal scan result. */
data class ReceiptScan(
  val title: String? = null,
  /** Major currency units, e.g. 15.95 rather than 1595 minor units. */
  val total: BigDecimal? = null,
  val date: LocalDate? = null,
  val categoryId: Int? = null,
) {
  val isEmpty: Boolean
    get() = title == null && total == null && date == null && categoryId == null

  /** Keep this scan's values and fill only absent fields from [fallback]. */
  fun completedBy(fallback: ReceiptScan) =
    ReceiptScan(
      title = title ?: fallback.title,
      total = total ?: fallback.total,
      date = date ?: fallback.date,
      categoryId = categoryId ?: fallback.categoryId,
    )
}

/** A category actually available to the group; no category is invented during matching. */
data class ReceiptCategory(val id: Int, val grouping: String, val name: String)

/** Pure text and geometry parsing for OCR output. */
object ReceiptText {
  data class Block(val text: String, val minX: Double, val midY: Double, val height: Double)

  data class Amount(val value: BigDecimal, val hasCents: Boolean)

  private val groupingCharacters = setOf(' ', '\u00a0', '\u202f', '\'', '\u2019')
  private val decimalCharacters = setOf('.', ',')
  private val totalKeywords =
    listOf(
      "total",
      "amount due",
      "balance due",
      "grand total",
      "to pay",
      "montant",
      "a payer",
      "somme",
    )
  private val notTotalKeywords =
    listOf(
      "sous-total",
      "sous total",
      "subtotal",
      "sub total",
      "total ht",
      "total h.t",
      "hors taxe",
      "tva",
      "vat",
      "tip",
      "pourboire",
      "change",
      "rendu",
    )
  private val notAName =
    listOf(
      "receipt",
      "invoice",
      "tax invoice",
      "customer copy",
      "merchant copy",
      "welcome",
      "thank you",
      "order",
      "facture",
      "ticket de caisse",
      "recu",
      "bienvenue",
      "merci",
      "duplicata",
    )

  private val dateFormatters =
    listOf(
      DateTimeFormatter.ISO_LOCAL_DATE,
      strictDate("d/M/uuuu"),
      strictDate("M/d/uuuu"),
      strictDate("d-M-uuuu"),
      strictDate("d.M.uuuu"),
    )
  private val dateCandidates =
    Regex("(?<!\\d)(?:\\d{4}-\\d{1,2}-\\d{1,2}|\\d{1,2}[/.\\-]\\d{1,2}[/.\\-]\\d{4})(?!\\d)")

  /** Sorts top-to-bottom and left-to-right, joining OCR blocks sharing a printed baseline. */
  fun rows(blocks: List<Block>): String {
    val rows = mutableListOf<MutableList<Block>>()
    for (block in blocks.sortedByDescending(Block::midY)) {
      val previous = rows.lastOrNull()?.firstOrNull()
      if (previous == null) {
        rows += mutableListOf(block)
      } else {
        val tolerance = minOf(previous.height, block.height).coerceAtLeast(0.001) / 2
        if (kotlin.math.abs(previous.midY - block.midY) < tolerance) rows.last() += block
        else rows += mutableListOf(block)
      }
    }
    return rows.joinToString("\n") { row ->
      row.sortedBy(Block::minX).joinToString("   ", transform = Block::text)
    }
  }

  fun read(
    transcript: String,
    categories: List<ReceiptCategory> = emptyList(),
    today: LocalDate = LocalDate.now(),
  ): ReceiptScan {
    val lines = transcript.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    val merchant = merchant(lines)
    return ReceiptScan(
      title = merchant,
      total = total(lines),
      date = date(transcript, today),
      categoryId = ReceiptCategories.guessFromMerchant(merchant, categories),
    )
  }

  fun number(text: String): BigDecimal? = amounts(text).firstOrNull()?.value

  fun date(transcript: String, today: LocalDate = LocalDate.now()): LocalDate? {
    val earliest = today.minusDays(2L * 365)
    val latest = today.plusDays(1)
    return dateCandidates
      .findAll(transcript)
      .mapNotNull { match ->
        dateFormatters.firstNotNullOfOrNull { formatter ->
          runCatching { LocalDate.parse(match.value, formatter) }.getOrNull()
        }
      }
      .firstOrNull { it >= earliest && it <= latest }
  }

  internal fun total(lines: List<String>): BigDecimal? {
    val candidates = lines.filter { names(totalKeywords, it) && !names(notTotalKeywords, it) }
    candidates.flatMap(::amounts).maxOfOrNull(Amount::value)?.let {
      return it
    }
    return lines.flatMap(::amounts).filter(Amount::hasCents).maxOfOrNull(Amount::value)
  }

  internal fun amounts(line: String): List<Amount> {
    val found = mutableListOf<Amount>()
    val run = StringBuilder()
    fun finish(terminator: Char?) {
      if (terminator != '%') {
        val value = run.toString().trimSeparators()
        amount(value)?.let(found::add)
      }
      run.setLength(0)
    }
    for (character in line) {
      if (character.isDigit() || character in groupingCharacters || character in decimalCharacters)
        run.append(character)
      else finish(character)
    }
    finish(null)
    return found
  }

  internal fun amount(run: String): Amount? {
    val chars = run.filterNot(groupingCharacters::contains)
    val digits = chars.filter(Char::isDigit).map { it.digitToInt().toString() }.joinToString("")
    if (digits.isEmpty()) return null
    val separator = chars.indexOfLast { it in decimalCharacters }
    if (separator < 0) return digits.toBigDecimalOrNull()?.let { Amount(it, false) }
    val fraction = chars.length - separator - 1
    if (fraction != 1 && fraction != 2)
      return digits.toBigDecimalOrNull()?.let { Amount(it, false) }
    val whole =
      chars.substring(0, separator).filter(Char::isDigit).map { it.digitToInt() }.joinToString("")
    val decimal =
      chars.substring(separator + 1).filter(Char::isDigit).map { it.digitToInt() }.joinToString("")
    return "$whole.$decimal".toBigDecimalOrNull()?.let { Amount(it, fraction == 2) }
  }

  internal fun merchant(lines: List<String>): String? =
    lines.take(6).firstNotNullOfOrNull { line ->
      val letters = line.count(Char::isLetter)
      if (
        line.length > 40 ||
          letters < 2 ||
          letters <= line.count(Char::isDigit) ||
          line.contains('@') ||
          fold(line).let { it.contains("www.") || it.contains("http") } ||
          names(notAName, line)
      )
        null
      else if (line.any(Char::isLowerCase)) line else titleCase(line)
    }

  internal fun names(keywords: List<String>, line: String): Boolean {
    val folded = fold(line)
    val words = Regex("[^\\p{L}]+").split(folded).filter(String::isNotEmpty).toSet()
    return keywords.any { keyword ->
      if (keyword.any { !it.isLetter() }) folded.contains(keyword) else keyword in words
    }
  }

  internal fun fold(text: String): String =
    Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD).filterNot {
      Character.getType(it) == Character.NON_SPACING_MARK.toInt()
    }

  private fun titleCase(text: String): String =
    text.lowercase(Locale.getDefault()).split(' ').joinToString(" ") { word ->
      word.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
      }
    }

  private fun String.trimSeparators(): String = trim { !it.isDigit() }

  private fun strictDate(pattern: String) =
    DateTimeFormatterBuilder()
      .appendPattern(pattern)
      .toFormatter(Locale.ROOT)
      .withResolverStyle(ResolverStyle.STRICT)
}

/** Resolves model labels and merchant keywords only against categories the server supplied. */
object ReceiptCategories {
  fun match(name: String?, categories: List<ReceiptCategory>): Int? {
    val wanted = name?.trim()?.takeIf(String::isNotEmpty)?.let(ReceiptText::fold) ?: return null
    val qualified = categories.firstOrNull {
      ReceiptText.fold("${it.grouping}/${it.name}") == wanted
    }
    return (qualified ?: categories.firstOrNull { ReceiptText.fold(it.name) == wanted })?.id
  }

  internal fun guessFromMerchant(name: String?, categories: List<ReceiptCategory>): Int? {
    if (name == null) return null
    return keywordsByCategory
      .firstOrNull { (category, keywords) -> ReceiptText.names(keywords, name) }
      ?.first
      ?.let { match(it, categories) }
  }

  private val keywordsByCategory =
    listOf(
      "Food and Drink/Groceries" to
        listOf("supermarket", "grocery", "groceries", "supermarche", "epicerie", "hypermarche"),
      "Food and Drink/Liquor" to
        listOf("liquor", "wines", "spirits", "brewery", "cave a vin", "caviste"),
      "Food and Drink/Dining Out" to
        listOf(
          "restaurant",
          "cafe",
          "coffee",
          "bistro",
          "brasserie",
          "pizzeria",
          "pizza",
          "bar",
          "pub",
          "diner",
          "grill",
          "sushi",
          "burger",
          "boulangerie",
          "patisserie",
          "traiteur",
          "creperie",
        ),
      "Transportation/Taxi" to listOf("taxi", "cab", "vtc"),
      "Transportation/Hotel" to listOf("hotel", "hostel", "auberge", "motel"),
      "Transportation/Parking" to listOf("parking", "stationnement"),
      "Transportation/Gas/Fuel" to
        listOf("fuel", "petrol", "essence", "gas station", "station service"),
      "Entertainment/Movies" to listOf("cinema", "cineplex", "multiplex"),
      "Entertainment/Entertainment" to listOf("theatre", "museum", "musee", "concert"),
      "Life/Medical Expenses" to
        listOf("pharmacy", "pharmacie", "clinic", "clinique", "hospital", "dentist", "dentiste"),
    )
}
