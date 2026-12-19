package dev.moonmark.launcher.domain

import java.time.DayOfWeek
import java.time.LocalDate

data class ShamsiDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) {
    val monthLatin: String
        get() = LATIN_MONTHS[(month - 1).coerceIn(0, 11)]

    val monthShortLatin: String
        get() = SHORT_LATIN_MONTHS[(month - 1).coerceIn(0, 11)]

    val monthPersian: String
        get() = PERSIAN_MONTHS[(month - 1).coerceIn(0, 11)]

    companion object {
        private val LATIN_MONTHS = arrayOf(
            "FARVARDIN", "ORDIBEHESHT", "KHORDAD", "TIR", "MORDAD", "SHAHRIVAR",
            "MEHR", "ABAN", "AZAR", "DEY", "BAHMAN", "ESFAND"
        )
        private val SHORT_LATIN_MONTHS = arrayOf(
            "FAR", "ORD", "KHR", "TIR", "MOR", "SHH",
            "MHR", "ABN", "AZR", "DEY", "BHM", "ESF"
        )
        private val PERSIAN_MONTHS = arrayOf(
            "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
        )
    }
}

/**
 * Pure-Kotlin exact Gregorian <-> Persian Solar Hijri (Jalali / Shamsi) calendar converter.
 * Zero external dependencies and 100% JVM unit-testable.
 */
object PersianCalendarLogic {

    fun fromGregorian(date: LocalDate): ShamsiDate {
        return fromGregorian(date.year, date.monthValue, date.dayOfMonth)
    }

    fun fromGregorian(gy: Int, gm: Int, gd: Int): ShamsiDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return ShamsiDate(year = jy, month = jm, day = jd)
    }

    /**
     * Exact mathematical inverse of [fromGregorian], validating month/day bounds via round-trip.
     */
    fun toGregorian(jy: Int, jm: Int, jd: Int): LocalDate? {
        if (jy !in 1200..1700 || jm !in 1..12 || jd !in 1..31) return null
        val jyAdj = jy + 1595
        var days = -355668 + (365 * jyAdj) + ((jyAdj / 33) * 8) + (((jyAdj % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 1
        while (gm <= 12 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        val candidate = runCatching { LocalDate.of(gy, gm, gd) }.getOrNull() ?: return null
        // Verify strict calendar validity (e.g., rejects Esfand 30 on non-leap Shamsi years)
        val roundTrip = fromGregorian(candidate)
        return if (roundTrip.year == jy && roundTrip.month == jm && roundTrip.day == jd) candidate else null
    }

    fun weekdayFullLatin(dow: DayOfWeek): String = when (dow) {
        DayOfWeek.SATURDAY -> "SHANBEH"
        DayOfWeek.SUNDAY -> "YEKSHANBEH"
        DayOfWeek.MONDAY -> "DOSHANBEH"
        DayOfWeek.TUESDAY -> "SESHANBEH"
        DayOfWeek.WEDNESDAY -> "CHAHARSHANBEH"
        DayOfWeek.THURSDAY -> "PANJSHANBEH"
        DayOfWeek.FRIDAY -> "JOMEH"
    }

    fun formatCompactLatin(date: LocalDate): String {
        val s = fromGregorian(date)
        return String.format(java.util.Locale.US, "%02d %s %04d", s.day, s.monthShortLatin, s.year)
    }

    fun formatCompactShort(date: LocalDate): String {
        val s = fromGregorian(date)
        return String.format(java.util.Locale.US, "%02d %s", s.day, s.monthShortLatin)
    }

    fun formatPersian(date: LocalDate): String {
        val s = fromGregorian(date)
        return "${toPersianDigits(s.day.toString())} ${s.monthPersian} ${toPersianDigits(s.year.toString())}"
    }

    fun weekdayShortLatin(dow: DayOfWeek): String = when (dow) {
        DayOfWeek.SATURDAY -> "SHN"
        DayOfWeek.SUNDAY -> "YEK"
        DayOfWeek.MONDAY -> "DOS"
        DayOfWeek.TUESDAY -> "SES"
        DayOfWeek.WEDNESDAY -> "CHA"
        DayOfWeek.THURSDAY -> "PNJ"
        DayOfWeek.FRIDAY -> "JOM"
    }

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(('۰'.code + (ch - '0')).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}
