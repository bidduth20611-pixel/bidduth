package com.example.util

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object BanglaFormatters {

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val banglaMonths = arrayOf(
        "জানুয়ারি",
        "ফেব্রুয়ারি",
        "মার্চ",
        "এপ্রিল",
        "মে",
        "জুন",
        "জুলাই",
        "আগস্ট",
        "সেপ্টেম্বর",
        "অক্টোবর",
        "নভেম্বর",
        "ডিসেম্বর"
    )

    fun toBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(banglaDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = banglaDigits.indexOf(ch)
            if (idx >= 0) {
                sb.append(('0'.code + idx).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseTakaAmount(input: String): Double? {
        val normalized = toEnglishDigits(input)
            .replace(",", "")
            .replace("৳", "")
            .trim()
        if (normalized.isEmpty()) return null
        val value = normalized.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite() || value <= 0.0) return null
        return (value * 100.0).roundToLong() / 100.0
    }

    fun parseNonNegativeNumber(input: String): Double? {
        val normalized = toEnglishDigits(input)
            .replace(",", "")
            .replace("৳", "")
            .trim()
        if (normalized.isEmpty()) return null
        val value = normalized.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite() || value < 0.0) return null
        return (value * 100.0).roundToLong() / 100.0
    }

    fun formatQuantity(quantity: Double): String {
        val rounded = (quantity * 100.0).roundToLong() / 100.0
        val whole = rounded.toLong()
        val frac = ((abs(rounded - whole)) * 100.0).roundToLong()
        val raw = if (frac > 0L) {
            val fracStr = String.format(Locale.US, "%02d", frac).trimEnd('0')
            "$whole.$fracStr"
        } else {
            whole.toString()
        }
        return toBanglaDigits(raw)
    }

    fun formatInputNumber(value: Double): String {
        val rounded = (value * 100.0).roundToLong() / 100.0
        val whole = rounded.toLong()
        val frac = ((abs(rounded - whole)) * 100.0).roundToLong()
        val raw = if (frac > 0L) {
            val fracStr = String.format(Locale.US, "%02d", frac).trimEnd('0')
            "$whole.$fracStr"
        } else {
            whole.toString()
        }
        return toBanglaDigits(raw)
    }

    fun formatTaka(amount: Double, includeSymbol: Boolean = true): String {
        val isNegative = amount < -0.004
        val absVal = abs(amount)
        val wholePart = absVal.toLong()
        val fractional = ((absVal - wholePart) * 100.0).roundToLong()

        val formattedWhole = formatSouthAsianGrouping(wholePart)
        val numberStr = if (fractional > 0L) {
            val fracStr = String.format(Locale.US, "%02d", fractional).trimEnd('0')
            "$formattedWhole.$fracStr"
        } else {
            formattedWhole
        }

        val banglaNumber = toBanglaDigits(numberStr)
        val prefix = if (isNegative) "-" else ""
        return if (includeSymbol) "${prefix}৳ $banglaNumber" else "${prefix}$banglaNumber"
    }

    fun formatCount(count: Int): String = toBanglaDigits(count.toString())

    fun formatPhoneForDisplay(phone: String): String = toBanglaDigits(phone.trim())

    private fun formatSouthAsianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.substring(s.length - 3)
        val rest = s.substring(0, s.length - 3)
        val groupedRest = StringBuilder()
        var i = rest.length
        while (i > 0) {
            val start = maxOf(0, i - 2)
            if (groupedRest.isNotEmpty()) {
                groupedRest.insert(0, ',')
            }
            groupedRest.insert(0, rest.substring(start, i))
            i = start
        }
        return "$groupedRest,$lastThree"
    }

    fun startOfDayMillis(epochMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(epochMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun daysAgoMillis(daysAgo: Int, hourOfDay: Int = 11, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun formatBanglaDate(epochMillis: Long): String {
        val todayStart = startOfDayMillis()
        val yesterdayStart = startOfDayMillis(todayStart - 24L * 60L * 60L * 1000L)
        val targetStart = startOfDayMillis(epochMillis)

        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val day = toBanglaDigits(cal.get(Calendar.DAY_OF_MONTH).toString())
        val month = banglaMonths[cal.get(Calendar.MONTH)]
        val year = toBanglaDigits(cal.get(Calendar.YEAR).toString())

        return when (targetStart) {
            todayStart -> "আজ, $day $month"
            yesterdayStart -> "গতকাল, $day $month"
            else -> "$day $month $year"
        }
    }

    fun formatBanglaDateFull(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val day = toBanglaDigits(cal.get(Calendar.DAY_OF_MONTH).toString())
        val month = banglaMonths[cal.get(Calendar.MONTH)]
        val year = toBanglaDigits(cal.get(Calendar.YEAR).toString())
        return "$day $month $year"
    }

    fun formatBanglaDateTime(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val datePart = formatBanglaDateFull(epochMillis)
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val period = when (hour24) {
            in 5..11 -> "সকাল"
            in 12..15 -> "দুপুর"
            in 16..18 -> "বিকাল"
            in 19..20 -> "সন্ধ্যা"
            else -> "রাত"
        }
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val timePart = toBanglaDigits(String.format(Locale.US, "%d:%02d", hour12, minute))
        return "$datePart, $period $timePart"
    }

    fun formatBanglaRelativeDateTime(epochMillis: Long): String {
        val todayStart = startOfDayMillis()
        val yesterdayStart = startOfDayMillis(todayStart - 24L * 60L * 60L * 1000L)
        val targetStart = startOfDayMillis(epochMillis)

        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val period = when (hour24) {
            in 5..11 -> "সকাল"
            in 12..15 -> "দুপুর"
            in 16..18 -> "বিকাল"
            in 19..20 -> "সন্ধ্যা"
            else -> "রাত"
        }
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val timePart = toBanglaDigits(String.format(Locale.US, "%d:%02d", hour12, minute))
        return when (targetStart) {
            todayStart -> "আজ $period $timePart"
            yesterdayStart -> "গতকাল $period $timePart"
            else -> "${formatBanglaDateFull(epochMillis)}, $period $timePart"
        }
    }

    fun normalizePhoneDigits(phone: String): String {
        return toEnglishDigits(phone).filter { it.isDigit() }
    }

    fun normalizeBdPhoneForWhatsApp(phone: String): String {
        val digits = normalizePhoneDigits(phone)
        return when {
            digits.startsWith("880") && digits.length >= 13 -> digits
            digits.startsWith("01") && digits.length == 11 -> "88$digits"
            digits.startsWith("1") && digits.length == 10 -> "880$digits"
            else -> digits
        }
    }

    fun buildWhatsAppReminderMessage(
        shopProfile: com.example.data.ShopProfile,
        customerName: String,
        dueAmount: Double
    ): String {
        val cleanShop = shopProfile.displayShopName
        val formattedDue = formatTaka(dueAmount)
        val sb = StringBuilder()
        sb.append("আসসালামু আলাইকুম $customerName,\n")
        sb.append("আশা করি ভালো আছেন। আপনার কাছে দোকানের বর্তমান বাকি $formattedDue টাকা রয়েছে।\n")
        sb.append("সুবিধা মতো পরিশোধ করলে কৃতজ্ঞ থাকব। ধন্যবাদ।\n\n")
        sb.append("— $cleanShop")
        if (shopProfile.ownerName.isNotBlank()) {
            sb.append("\nপ্রোঃ ${shopProfile.ownerName.trim()}")
        }
        if (shopProfile.address.isNotBlank()) {
            sb.append("\nঠিকানা: ${shopProfile.address.trim()}")
        }
        if (shopProfile.phone.isNotBlank()) {
            sb.append("\nমোবাইল: ${formatPhoneForDisplay(shopProfile.phone)}")
        }
        return sb.toString()
    }

    fun buildCashMemoWhatsAppMessage(
        shopProfile: com.example.data.ShopProfile,
        cashSale: com.example.data.CashSaleEntity
    ): String {
        val cleanShop = shopProfile.displayShopName
        val greeting = if (cashSale.customerName.isNotBlank()) {
            "আসসালামু আলাইকুম ${cashSale.customerName.trim()},"
        } else {
            "আসসালামু আলাইকুম,"
        }
        val sb = StringBuilder()
        sb.append("🧾 *নগদ ক্যাশ মেমো*\n")
        sb.append("$greeting\n")
        sb.append("আপনার কেনাকাটার বিবরণ:\n")
        sb.append("• তারিখ: ${formatBanglaDateFull(cashSale.dateMillis)}\n")
        sb.append("• পণ্য: ${cashSale.productName}\n")
        sb.append("• পরিমাণ: ${formatQuantity(cashSale.quantity)} ${cashSale.unit}\n")
        sb.append("• একক দর: ${formatTaka(cashSale.unitSellingPrice)}\n")
        sb.append("• মোট নগদ পরিশোধ: *${formatTaka(cashSale.totalAmount)}*\n")
        if (cashSale.note.isNotBlank()) {
            sb.append("• নোট: ${cashSale.note.trim()}\n")
        }
        sb.append("\nধন্যবাদ — আবার আসবেন।\n\n")
        sb.append("— $cleanShop")
        if (shopProfile.ownerName.isNotBlank()) {
            sb.append("\nপ্রোঃ ${shopProfile.ownerName.trim()}")
        }
        if (shopProfile.address.isNotBlank()) {
            sb.append("\nঠিকানা: ${shopProfile.address.trim()}")
        }
        if (shopProfile.phone.isNotBlank()) {
            sb.append("\nমোবাইল: ${formatPhoneForDisplay(shopProfile.phone)}")
        }
        return sb.toString()
    }

    fun defaultBackupFileName(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val yyyy = cal.get(Calendar.YEAR)
        val mm = cal.get(Calendar.MONTH) + 1
        val dd = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "bakir_khata_backup_%04d-%02d-%02d.json", yyyy, mm, dd)
    }

    fun getInitialGlyph(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "ক"
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val preferredWord = words.firstOrNull { word ->
            word != "মোঃ" && word != "মো." && word != "হাজী" && word != "মিসেস"
        } ?: words.first()
        return preferredWord.take(1)
    }
}
