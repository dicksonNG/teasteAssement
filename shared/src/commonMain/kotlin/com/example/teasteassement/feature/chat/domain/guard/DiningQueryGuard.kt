package com.example.teasteassement.feature.chat.domain.guard

/**
 * Zero-cost, on-device check that runs BEFORE any Gemini call: blocks over-long input and
 * obviously off-topic requests (code, homework, essays, translation) so they cost 0 tokens.
 *
 * It is deliberately conservative. A false block annoys a real user, while a missed one only
 * costs one cheap request that Gemini's own `isOffTopic` guardrail then catches. So:
 * - Code is blocked on structural patterns (``` fences, `fun x(`, `SELECT … FROM`), not on
 *   bare words: "fun place to eat", "cooking class" and "imported wagyu" are fine.
 * - Off-topic words (功課, 寫文章…) only block when the message mentions no food or dining at all:
 *   "做完功課想食宵夜" passes.
 */
object DiningQueryGuard {
    const val MAX_LENGTH = 200

    sealed interface Result {
        data object Allowed : Result
        data class Blocked(val reason: Reason) : Result
    }

    enum class Reason { TOO_LONG, CODE, OFF_TOPIC }

    fun check(text: String): Result {
        val trimmed = text.trim()
        return when {
            trimmed.length > MAX_LENGTH -> Result.Blocked(Reason.TOO_LONG)
            CodePatterns.any { it.containsMatchIn(trimmed) } -> Result.Blocked(Reason.CODE)
            OffTopicPatterns.any { it.containsMatchIn(trimmed) } && !mentionsDining(trimmed) ->
                Result.Blocked(Reason.OFF_TOPIC)
            else -> Result.Allowed
        }
    }

    /** Polite Hong Kong Cantonese refusal shown instead of calling the AI. */
    fun refusalMessage(reason: Reason): String = when (reason) {
        Reason.TOO_LONG -> "講短少少啦，$MAX_LENGTH 字以內就得，例如想食咩、喺邊區、幾多錢。"
        Reason.CODE, Reason.OFF_TOPIC -> "我淨係識幫你搵大溫嘅餐廳同美食，呢樣就幫唔到手喇。想食啲咩？"
    }

    fun mentionsDining(text: String): Boolean {
        val lower = text.lowercase()
        return DiningWords.any { it in lower }
    }

    private val CodePatterns = listOf(
        Regex("```"),
        // A declaration needs code punctuation after the parameter list, so English like
        // "any fun place (cheap) to eat" is not mistaken for `fun place(...)`.
        Regex("""\b(fun|def|function|void)\s+\w+\s*\([^)]*\)\s*[{:=]"""),
        // `class Foo(val a: Int)`, `class Foo {`, `class Foo<T>`, `class Foo : Bar` — but not
        // "cooking class Richmond (weekend)".
        Regex("""\bclass\s+[A-Z]\w*\s*(\([^)]*:|\{|<|:)"""),
        Regex("""\bimport\s+[a-z]+(\.[a-zA-Z_*]+)+"""),
        Regex("""\b(from\s+\w+\s+import|#include\s*<|public\s+static|console\.log|System\.out)"""),
        // Upper-case SQL keywords with a plain column list. Case-sensitive on purpose: everyday
        // English "select a restaurant from Richmond" must stay allowed.
        Regex("""\bSELECT\s+[\w*.,\s]+?\s+FROM\s+\w+"""),
        Regex("""\bselect\s+\*\s+from\s+\w+""", RegexOption.IGNORE_CASE),
        Regex("""</?(div|span|html|script|body)\b""", RegexOption.IGNORE_CASE),
        Regex("""[;{}]\s*\n.*[;{}]"""),
    )

    private val OffTopicPatterns = listOf(
        Regex("寫\\s*(code|program|程式|程序|script)", RegexOption.IGNORE_CASE),
        Regex("寫(篇|一篇)?(文章|essay|作文|論文|報告|cv|resume|email|信)", RegexOption.IGNORE_CASE),
        Regex("(做|教我做|幫我做)?功課|homework|assignment|作業", RegexOption.IGNORE_CASE),
        Regex("翻譯|translate", RegexOption.IGNORE_CASE),
        Regex("debug|coding|編程|python|javascript|kotlin|java\\b|sql\\b", RegexOption.IGNORE_CASE),
        Regex("數學|math|equation|方程", RegexOption.IGNORE_CASE),
    )

    private val DiningWords = listOf(
        "食", "飲", "餐", "菜", "飯", "麵", "粉", "粥", "湯", "茶", "咖啡", "甜品", "點心", "火鍋", "壽司",
        "拉麵", "外賣", "訂座", "訂位", "menu", "餐牌", "宵夜", "早餐", "午餐", "晚餐", "brunch",
        "restaurant", "food", "eat", "dinner", "lunch", "breakfast", "cafe", "bar", "dish", "cuisine",
    )
}
