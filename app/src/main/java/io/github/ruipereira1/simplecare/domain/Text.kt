package io.github.ruipereira1.simplecare.domain

import java.text.Normalizer

private val DIACRITICS = Regex("\\p{Mn}+")

/** Forma simplificada para pesquisar sem acentos nem maiúsculas. */
fun String.searchable(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase().trim()

fun initials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.firstOrNull()?.isLetter() == true }
    return when (words.size) {
        0 -> "?"
        1 -> words[0].take(1)
        else -> words.first().take(1) + words.last().take(1)
    }.uppercase()
}

/** Números que o Android só deixa marcar através do telefone do sistema. */
fun isEmergencyNumber(number: String): Boolean =
    number.filter { it.isDigit() } in setOf("112", "911", "999")
