package dev.moonmark.launcher.keyboard

import dev.moonmark.launcher.model.KeyboardLanguage
import java.util.Locale
import kotlin.math.abs

/**
 * Dependency-free, 100% offline bilingual (EN / فارسی) word suggestion & local learning engine.
 * Supports prefix completion, Persian half-space (ZWNJ / نیم‌فاصله) auto-rescue (`میخوام` -> `می‌خوام`),
 * 1-edit-distance typo correction, and user-frequency ranking.
 */
object KeyboardSuggestionEngine {
    private const val ZWNJ = '\u200C'

    fun extractCurrentWord(textBeforeCursor: String, language: KeyboardLanguage): String {
        if (textBeforeCursor.isEmpty()) return ""
        var start = textBeforeCursor.length
        while (start > 0) {
            val ch = textBeforeCursor[start - 1]
            if (isWordChar(ch, language)) {
                start--
            } else {
                break
            }
        }
        if (start >= textBeforeCursor.length) return ""
        val word = textBeforeCursor.substring(start)
        return if (word.length in 1..32 && word.any { it.isLetter() }) word else ""
    }

    fun isWordChar(ch: Char, language: KeyboardLanguage): Boolean {
        return when (language) {
            KeyboardLanguage.FA -> KeyboardTextLogic.isPersianOrArabic(ch.toString()) || ch == ZWNJ
            KeyboardLanguage.EN -> ch in 'a'..'z' || ch in 'A'..'Z' || ch == '\''
        }
    }

    fun normalizePersian(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                'ي', 'ى' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة' -> sb.append('ه')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun suggest(
        rawPrefix: String,
        language: KeyboardLanguage,
        userWords: Map<String, Int> = emptyMap(),
        limit: Int = 3
    ): List<String> {
        val trimmed = rawPrefix.trim()
        if (trimmed.isEmpty() || trimmed.length > 32 || limit <= 0) return emptyList()

        val normPrefix = when (language) {
            KeyboardLanguage.FA -> normalizePersian(trimmed)
            KeyboardLanguage.EN -> trimmed.lowercase(Locale.US)
        }
        val strippedPrefix = normPrefix.replace(ZWNJ.toString(), "")
        val baseDict = if (language == KeyboardLanguage.FA) PERSIAN_WORDS else ENGLISH_WORDS

        val isAllCaps = language == KeyboardLanguage.EN && trimmed.length >= 2 &&
            trimmed.all { !it.isLetter() || it.isUpperCase() }
        val isCapitalized = language == KeyboardLanguage.EN &&
            trimmed.firstOrNull()?.isUpperCase() == true && !isAllCaps

        fun applyCase(word: String): String = when {
            language != KeyboardLanguage.EN -> word
            isAllCaps -> word.uppercase(Locale.US)
            isCapitalized -> word.replaceFirstChar { it.uppercase(Locale.US) }
            else -> word
        }

        val scored = LinkedHashMap<String, Double>(32)

        fun consider(candidateRaw: String, baseScore: Double) {
            val cand = if (language == KeyboardLanguage.FA) normalizePersian(candidateRaw) else candidateRaw.lowercase(Locale.US)
            if (cand.isEmpty()) return
            val candStripped = cand.replace(ZWNJ.toString(), "")

            val matchScore: Double? = when {
                cand == normPrefix -> baseScore + 15.0
                language == KeyboardLanguage.FA && candStripped == strippedPrefix && cand != normPrefix ->
                    baseScore + 95.0 // Strong boost for ZWNJ rescue (e.g. میخوام -> می‌خوام)
                cand.startsWith(normPrefix) -> {
                    val extraLenPenalty = (cand.length - normPrefix.length) * 1.4
                    baseScore + 65.0 - extraLenPenalty
                }
                language == KeyboardLanguage.FA && candStripped.startsWith(strippedPrefix) -> {
                    val extraLenPenalty = (candStripped.length - strippedPrefix.length) * 1.4
                    baseScore + 60.0 - extraLenPenalty
                }
                normPrefix.length >= 3 && abs(candStripped.length - strippedPrefix.length) <= 1 &&
                    damerauDistanceAtMostOne(strippedPrefix, candStripped) -> {
                    baseScore + 28.0
                }
                else -> null
            }

            if (matchScore != null) {
                val formatted = applyCase(cand)
                val prev = scored[formatted]
                if (prev == null || matchScore > prev) {
                    scored[formatted] = matchScore
                }
            }
        }

        // 1. User-learned words (filtered by language script)
        for ((word, freq) in userWords) {
            val isFaWord = KeyboardTextLogic.isPersianOrArabic(word)
            if ((language == KeyboardLanguage.FA) != isFaWord) continue
            val boost = 45.0 + (freq.coerceAtMost(200) * 0.5)
            consider(word, boost)
        }

        // 2. Bundled frequency-ordered vocabulary
        baseDict.forEachIndexed { idx, word ->
            val rankScore = (baseDict.size - idx).toDouble() / baseDict.size.toDouble() * 35.0
            consider(word, rankScore)
        }

        val ranked = scored.entries
            .sortedByDescending { it.value }
            .map { it.key }

        // If the exact typed word already matches and there are better completions, avoid cluttering slot 1
        val filtered = if (ranked.size > limit && ranked.first().equals(trimmed, ignoreCase = false)) {
            ranked.drop(1)
        } else {
            ranked
        }
        return filtered.take(limit)
    }

    private fun damerauDistanceAtMostOne(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 1) return false
        if (a == b) return true
        var i = 0
        var j = 0
        var edits = 0
        while (i < la && j < lb) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                edits++
                if (edits > 1) return false
                // Adjacent transposition (e.g. "teh" -> "the")
                if (la == lb && i + 1 < la && a[i] == b[j + 1] && a[i + 1] == b[j]) {
                    i += 2
                    j += 2
                } else if (la > lb) {
                    i++
                } else if (lb > la) {
                    j++
                } else {
                    i++
                    j++
                }
            }
        }
        if (i < la || j < lb) edits++
        return edits <= 1
    }

    private val ENGLISH_WORDS: List<String> = listOf(
        "the", "and", "you", "that", "have", "for", "not", "with", "this", "but",
        "from", "they", "what", "about", "would", "there", "their", "will", "when", "make",
        "can", "like", "time", "just", "know", "take", "people", "into", "year", "your",
        "good", "some", "could", "them", "other", "than", "then", "now", "look", "only",
        "come", "its", "over", "think", "also", "back", "after", "use", "work", "first",
        "well", "even", "want", "because", "these", "give", "most", "hello", "hey", "hi",
        "thanks", "thank", "please", "sorry", "okay", "sure", "great", "awesome", "nice", "cool",
        "yes", "yeah", "maybe", "today", "tomorrow", "yesterday", "tonight", "morning", "evening", "night",
        "minute", "minutes", "hour", "hours", "week", "month", "ready", "done", "working", "started",
        "finished", "update", "updated", "version", "release", "github", "commit", "push", "pull", "branch",
        "build", "test", "debug", "android", "launcher", "moonmark", "keyboard", "settings", "theme", "wallpaper",
        "screen", "battery", "widget", "calendar", "weather", "focus", "timer", "message", "messages", "call",
        "phone", "email", "contact", "address", "number", "password", "search", "open", "close", "save",
        "delete", "remove", "cancel", "confirm", "continue", "check", "checked", "install", "download", "upload",
        "file", "folder", "photo", "camera", "video", "music", "audio", "sound", "volume", "silent",
        "meeting", "schedule", "project", "feature", "issue", "problem", "fixed", "change", "changes", "review",
        "deploy", "server", "client", "network", "internet", "offline", "online", "local", "cloud", "backup",
        "restore", "export", "import", "config", "profile", "account", "login", "sign", "security", "private",
        "vault", "hidden", "pinned", "recent", "history", "order", "manual", "auto", "automatic", "smart",
        "really", "actually", "already", "always", "never", "still", "again", "before", "between", "through",
        "where", "which", "while", "should", "might", "every", "everything", "something", "nothing", "anything",
        "someone", "everyone", "anyone", "better", "best", "more", "much", "many", "very", "little",
        "right", "left", "down", "next", "last", "long", "short", "small", "large", "high",
        "need", "needs", "help", "send", "sent", "sending", "wait", "waiting", "coming", "going",
        "home", "office", "place", "city", "world", "friend", "friends", "family", "team", "group",
        "happy", "glad", "love", "hope", "wish", "welcome", "congrats", "perfect", "sounds", "looks",
        "agree", "understand", "remember", "forget", "question", "answer", "detail", "details", "note", "notes",
        "list", "task", "tasks", "habit", "habits", "daily", "weekly", "monthly", "report", "status",
        "progress", "complete", "completed", "pending", "error", "warning", "success", "failed", "retry", "refresh",
        "sync", "synced", "fast", "clean", "simple", "minimal", "modern", "pixel", "lunar", "dark",
        "light", "mode", "style", "font", "icon", "icons", "layout", "grid", "dock", "gesture"
    )

    private val PERSIAN_WORDS: List<String> = listOf(
        "سلام", "خوبی", "خوبم", "ممنون", "مرسی", "متشکرم", "لطفاً", "خواهش", "چطوری", "چطور",
        "بله", "آره", "نه", "باشه", "حتماً", "البته", "درست", "عالی", "خوب", "بد",
        "من", "تو", "او", "ما", "شما", "آنها", "این", "آن", "همه", "هیچ",
        "که", "از", "به", "در", "با", "برای", "روی", "توی", "پیش", "بعد",
        "قبل", "تا", "یا", "اما", "ولی", "اگر", "چون", "وقتی", "هم", "فقط",
        "خیلی", "کم", "زیاد", "بیشتر", "بهتر", "بهترین", "جدید", "قدیمی", "بزرگ", "کوچک",
        "امروز", "فردا", "دیروز", "الان", "همین", "بعداً", "ساعت", "دقیقه", "روز", "شب",
        "صبح", "ظهر", "عصر", "هفته", "ماه", "سال", "زمان", "وقت", "تاریخ", "تقویم",
        "می‌خواهم", "می‌خوام", "می‌شود", "می‌شه", "می‌کنم", "می‌کنی", "می‌کند", "می‌کنیم", "می‌کنید", "می‌کنند",
        "می‌توانم", "می‌تونم", "می‌توانی", "می‌تواند", "می‌دانم", "می‌دونم", "می‌گویم", "می‌گم", "می‌روم", "می‌رم",
        "می‌آیم", "می‌بینم", "می‌گیرم", "می‌دهم", "می‌فرستم", "می‌نویسم", "می‌خوانم", "می‌ماند", "می‌رسد", "می‌گذرد",
        "نمی‌خواهم", "نمی‌خوام", "نمی‌شود", "نمی‌شه", "نمی‌کنم", "نمی‌توانم", "نمی‌تونم", "نمی‌دانم", "نمی‌دونم", "نمی‌بینم",
        "انجام", "کار", "کارها", "پروژه", "جلسه", "قرار", "برنامه", "برنامه‌ها", "گوشی", "موبایل",
        "پیام", "تماس", "زنگ", "ایمیل", "آدرس", "شماره", "رمز", "حساب", "کاربر", "تیم",
        "خانه", "شرکت", "دفتر", "خیابان", "شهر", "تهران", "ایران", "دوست", "خانواده", "همکار",
        "صفحه", "تنظیمات", "قابلیت", "امکانات", "تغییرات", "آپدیت", "به‌روزرسانی", "نسخه", "نصب", "دانلود",
        "آپلود", "ارسال", "دریافت", "ذخیره", "حذف", "ویرایش", "اضافه", "تأیید", "لغو", "بستن",
        "باز", "جستجو", "مرتب‌سازی", "ترتیب", "استفاده", "تازه‌تر", "بالاتر", "پایین‌تر", "خودکار", "دستی",
        "کیبورد", "صفحه‌کلید", "لانچر", "مون‌مارک", "گیتهاب", "کامیت", "پوش", "ریلیز", "بیلد", "تست",
        "خطا", "مشکل", "حل", "بررسی", "چک", "آماده", "شروع", "پایان", "ادامه", "توقف",
        "فکر", "نظر", "پیشنهاد", "سؤال", "جواب", "پاسخ", "توضیح", "اطلاعات", "گزارش", "نتیجه",
        "فایل", "پوشه", "عکس", "فیلم", "صدا", "آهنگ", "دوربین", "اینترنت", "آفلاین", "آنلاین",
        "شارژ", "باتری", "نور", "تم", "فونت", "آیکون", "ویجت", "اعلان", "اعلان‌ها", "یادآور",
        "تمرکز", "عادت", "عادت‌ها", "چک‌لیست", "یادداشت", "شمسی", "میلادی", "هواشناسی", "نقشه", "مسیر",
        "هست", "نیست", "بود", "نبود", "شد", "نشد", "دارم", "داری", "دارد", "داریم",
        "ندارم", "ندارد", "باید", "نباید", "شاید", "لطف", "زحمت", "موفق", "سلامت", "خوشحال",
        "واقعاً", "دقیقاً", "تقریباً", "کاملاً", "اصلاً", "معمولاً", "سریع", "ساده", "تمیز", "کامل",
        "بفرست", "بگو", "ببین", "بیا", "برو", "بنویس", "بگیر", "بده", "بزن", "بخوان",
        "شده", "کرده", "گفته", "داده", "گرفته", "فرستاده", "نوشته", "آمده", "رفته", "مانده",
        "می‌شد", "می‌کردم", "می‌خواست", "می‌توانست", "به‌صورت", "به‌طور", "به‌همراه", "به‌زودی", "درحال", "هم‌اکنون"
    )
}
