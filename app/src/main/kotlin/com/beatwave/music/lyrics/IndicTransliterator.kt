/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.lyrics

/**
 * Lightweight, zero-dependency offline Devanagari & Gurmukhi -> Roman/Hinglish
 * transliterator for instant sing-along lyrics toggling.
 */
object IndicTransliterator {
    private val SCRIPT_REGEX = Regex("""[\u0900-\u0A7F]""")

    private val DEVANAGARI_VOWELS = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o",
        'ऍ' to "e", 'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o",
        'ॅ' to "e", 'ं' to "n", 'ँ' to "n", 'ः' to "h",
    )

    private val DEVANAGARI_CONSONANTS = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'ळ' to "l", 'व' to "v",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
    )

    private val DEVANAGARI_NUKTA = mapOf(
        "क\u093C" to "q", "ख\u093C" to "kh", "ग\u093C" to "gh", "ज\u093C" to "z",
        "ड\u093C" to "r", "ढ\u093C" to "rh", "फ\u093C" to "f",
    )

    private val GURMUKHI_MAP = mapOf(
        'ਅ' to "a", 'ਆ' to "aa", 'ਇ' to "i", 'ਈ' to "ee", 'ਉ' to "u", 'ਊ' to "oo",
        'ਏ' to "e", 'ਐ' to "ai", 'ਓ' to "o", 'ਔ' to "au",
        'ਾ' to "aa", 'ਿ' to "i", 'ੀ' to "ee", 'ੁ' to "u", 'ੂ' to "oo",
        'ੇ' to "e", 'ੈ' to "ai", 'ੋ' to "o", 'ੌ' to "au", 'ੰ' to "n", 'ਂ' to "n",
        'ਕ' to "k", 'ਖ' to "kh", 'ਗ' to "g", 'ਘ' to "gh", 'ਚ' to "ch", 'ਛ' to "chh",
        'ਜ' to "j", 'ਝ' to "jh", 'ਟ' to "t", 'ਠ' to "th", 'ਡ' to "d", 'ਢ' to "dh",
        'ਣ' to "n", 'ਤ' to "t", 'ਥ' to "th", 'ਦ' to "d", 'ਧ' to "dh", 'ਨ' to "n",
        'ਪ' to "p", 'ਫ' to "ph", 'ਬ' to "b", 'ਭ' to "bh", 'ਮ' to "m",
        'ਯ' to "y", 'ਰ' to "r", 'ਲ' to "l", 'ਵ' to "v", 'ਸ' to "s", 'ਹ' to "h",
    )

    private val GURMUKHI_NUKTA = mapOf(
        "ਸ\u0A3C" to "sh", "ਜ\u0A3C" to "z", "ਫ\u0A3C" to "f",
    )

    private val MATRA_SET = setOf(
        'ा', 'ि', 'ी', 'ु', 'ू', 'ृ', 'े', 'ै', 'ो', 'ौ', 'ॉ', 'ॅ', '्',
        'ਾ', 'ਿ', 'ੀ', 'ੁ', 'ੂ', 'ੇ', 'ੈ', 'ੋ', 'ੌ', '੍',
    )

    fun hasIndic(text: String): Boolean = SCRIPT_REGEX.containsMatchIn(text)

    fun toHinglish(input: String): String {
        if (!hasIndic(input)) return input
        val sb = StringBuilder(input.length * 2)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            val next = input.getOrNull(i + 1)
            // Skip stray nukta / virama combining marks
            if (ch == '्' || ch == '੍' || ch == '\u093C' || ch == '\u0A3C') {
                i++
                continue
            }
            val isDevanagariNukta = next == '\u093C'
            val isGurmukhiNukta = next == '\u0A3C'
            val dNukta = if (isDevanagariNukta) DEVANAGARI_NUKTA["$ch$next"] else null
            val gNukta = if (isGurmukhiNukta) GURMUKHI_NUKTA["$ch$next"] else null
            val consumedNukta = dNukta != null || gNukta != null
            val after = if (consumedNukta) input.getOrNull(i + 2) else next

            val dCons = dNukta ?: DEVANAGARI_CONSONANTS[ch]
            val gVal = gNukta ?: GURMUKHI_MAP[ch]
            when {
                dCons != null -> {
                    sb.append(dCons)
                    val suppressed = after == '्' || after in MATRA_SET || after == null || after.isWhitespace() || !after.isLetter()
                    if (!suppressed) sb.append('a')
                }
                DEVANAGARI_VOWELS.containsKey(ch) -> sb.append(DEVANAGARI_VOWELS[ch])
                gVal != null -> {
                    sb.append(gVal)
                    val isConsonant = ch in 'ਕ'..'ਹ'
                    if (isConsonant && after != '੍' && after !in MATRA_SET && after != null && !after.isWhitespace() && after.isLetter()) {
                        sb.append('a')
                    }
                }
                ch == '।' || ch == '॥' -> sb.append('.')
                else -> sb.append(ch)
            }
            i += if (consumedNukta) 2 else 1
        }
        return sb.toString()
    }
}
