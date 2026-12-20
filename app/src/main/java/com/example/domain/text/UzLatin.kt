package com.example.domain.text

/**
 * Eski o'zbek yozuvini yangi o'zbek lotin alifbosiga o'tkazadi:
 * o' -> Ö, g' -> Ğ, sh -> Ş, ch -> Ç, ayrim apostrof (ʼ) olib tashlanadi.
 * Ism, ogohlantirish va xabarlar saqlanishidan oldin hamda o'qilganda ishlatiladi.
 */
object UzLatin {
    private const val APOSTROPHES = "\u2018\u2019\u02BB\u02BC'`"
    private val afterO = Regex("([oO])[$APOSTROPHES]")
    private val afterG = Regex("([gG])[$APOSTROPHES]")
    private val sh = Regex("sh", RegexOption.IGNORE_CASE)
    private val ch = Regex("ch", RegexOption.IGNORE_CASE)
    private val betweenLetters = Regex("(?<=\\p{L})[$APOSTROPHES](?=\\p{L})")

    fun toNew(text: String): String {
        if (text.isEmpty()) return text
        var r = afterO.replace(text) { if (it.groupValues[1] == "O") "Ö" else "ö" }
        r = afterG.replace(r) { if (it.groupValues[1] == "G") "Ğ" else "ğ" }
        r = sh.replace(r) { m -> if (m.value[0].isUpperCase()) "Ş" else "ş" }
        r = ch.replace(r) { m -> if (m.value[0].isUpperCase()) "Ç" else "ç" }
        return betweenLetters.replace(r, "")
    }
}
