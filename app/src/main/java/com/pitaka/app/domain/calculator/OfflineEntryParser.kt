package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.LocalDate
import java.util.Locale

data class ParsedQuickEntry(
    val amountCentavos: Long?,
    val direction: CategoryDirection,
    val walletId: String?,
    val categoryId: String?,
    val date: LocalDate,
    val note: String,
    val labelNames: List<String> = emptyList(),
)

/**
 * 100% offline, deterministic Taglish/English shorthand parser for Quick Add.
 * Examples:
 * - "kape 120 gcash" -> Expense, ₱120.00, Food, GCash, note "kape"
 * - "pamasahe 35+15" -> Expense, ₱50.00, Fare & transport, note "pamasahe"
 * - "sweldo 15k bpi" -> Income, ₱15,000.00, Salary, BPI, note "sweldo"
 * - "lunch 180 yesterday cash" -> Expense, ₱180.00, Food, Cash, date = yesterday
 */
object OfflineEntryParser {

    private val AMOUNT_TOKEN_REGEX = Regex("^[₱p]?(\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?)(k)?([+-]\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?(?:k)?)*$", RegexOption.IGNORE_CASE)
    private val K_TERM_REGEX = Regex("(\\d+(?:\\.\\d{1,2})?)k\\b", RegexOption.IGNORE_CASE)
    private val WORD_SPLIT_REGEX = Regex("[^a-z0-9]+")

    private val FOOD_KEYWORDS = setOf(
        "kape", "coffee", "lunch", "dinner", "breakfast", "almusal", "tanghalian", "hapunan",
        "merienda", "snacks", "snack", "food", "pagkain", "groceries", "grocery", "palengke",
        "tapsilog", "jollibee", "mcdo", "milktea", "water", "tubig", "ulams", "ulam", "rice", "bigas",
    )
    private val FARE_KEYWORDS = setOf(
        "pamasahe", "fare", "jeep", "bus", "mrt", "lrt", "grab", "angkas", "joyride", "moveit",
        "tricycle", "trike", "taxi", "commute", "transport", "gas", "gasolina", "fuel", "parking", "toll",
    )
    private val LOAD_KEYWORDS = setOf(
        "load", "data", "promo", "globe", "smart", "tm", "tnt", "dito", "gomo", "prepaid",
    )
    private val BILLS_KEYWORDS = setOf(
        "meralco", "maynilad", "manilawater", "pldt", "converge", "wifi", "internet", "rent", "upa",
        "kuryente", "electricity", "bill", "bills", "netflix", "spotify", "tuition",
    )
    private val SCHOOL_KEYWORDS = setOf(
        "school", "baon", "print", "printing", "photocopy", "xerox", "notebook", "pen", "ballpen", "supplies", "book",
    )
    private val PERSONAL_KEYWORDS = setOf(
        "personal", "shopping", "lazada", "shopee", "clothes", "damit", "haircut", "gupit", "medicine", "gamot", "watsons",
    )
    private val INCOME_SALARY_KEYWORDS = setOf("sweldo", "salary", "sahod", "payday", "payroll", "bonus")
    private val INCOME_ALLOWANCE_KEYWORDS = setOf("allowance", "baon", "padala", "remittance")
    private val INCOME_SIDELINE_KEYWORDS = setOf("sideline", "freelance", "raket", "commission", "tip", "benta")
    private val INCOME_GIFT_KEYWORDS = setOf("gift", "regalo", "aguinaldo", "pamasko")

    fun parse(
        input: String,
        wallets: List<WalletWithBalance>,
        expenseCategories: List<Category>,
        incomeCategories: List<Category>,
        defaultDirection: CategoryDirection = CategoryDirection.EXPENSE,
        defaultWalletId: String? = null,
        today: LocalDate = LocalDate.now(),
    ): ParsedQuickEntry {
        val rawTokens = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (rawTokens.isEmpty()) {
            return ParsedQuickEntry(
                amountCentavos = null,
                direction = defaultDirection,
                walletId = defaultWalletId,
                categoryId = null,
                date = today,
                note = "",
            )
        }

        var amountCentavos: Long? = null
        var matchedWalletId: String? = null
        var matchedDate: LocalDate = today
        val noteTokens = mutableListOf<String>()
        val extractedLabels = mutableListOf<String>()

        for (token in rawTokens) {
            if (token.startsWith("#") && token.length > 1) {
                val cleanedTag = token.removePrefix("#").replace(Regex("[^A-Za-z0-9_-]"), "").take(24)
                if (cleanedTag.isNotEmpty() && extractedLabels.none { it.equals(cleanedTag, ignoreCase = true) }) {
                    extractedLabels.add(cleanedTag)
                    continue
                }
            }
            val lower = token.lowercase(Locale.US)

            if (lower == "yesterday" || lower == "kahapon") {
                matchedDate = today.minusDays(1)
                continue
            }
            if (lower == "today" || lower == "ngayon") {
                matchedDate = today
                continue
            }

            if (amountCentavos == null) {
                val parsedAmt = parseAmountToken(token)
                if (parsedAmt != null && parsedAmt > 0L) {
                    amountCentavos = parsedAmt
                    continue
                }
            }

            if (matchedWalletId == null) {
                val walletMatch = wallets.firstOrNull { w ->
                    val wLower = w.wallet.name.lowercase(Locale.US)
                    wLower == lower || (lower.length >= 3 && wLower.startsWith(lower))
                }
                if (walletMatch != null) {
                    matchedWalletId = walletMatch.wallet.id
                    continue
                }
            }

            noteTokens.add(token)
        }

        val lowerWords = noteTokens.map { it.lowercase(Locale.US) }

        // Detect income vs expense from keywords
        val inferredIncomeCat = matchIncomeCategory(lowerWords, incomeCategories)
        val inferredExpenseCat = matchExpenseCategory(lowerWords, expenseCategories)

        val resolvedDirection: CategoryDirection
        val resolvedCategoryId: String?
        when {
            inferredIncomeCat != null && inferredExpenseCat == null -> {
                resolvedDirection = CategoryDirection.INCOME
                resolvedCategoryId = inferredIncomeCat.id
            }
            inferredExpenseCat != null && inferredIncomeCat == null -> {
                resolvedDirection = CategoryDirection.EXPENSE
                resolvedCategoryId = inferredExpenseCat.id
            }
            defaultDirection == CategoryDirection.INCOME && inferredIncomeCat != null -> {
                resolvedDirection = CategoryDirection.INCOME
                resolvedCategoryId = inferredIncomeCat.id
            }
            else -> {
                resolvedDirection = defaultDirection
                resolvedCategoryId = if (defaultDirection == CategoryDirection.INCOME) {
                    inferredIncomeCat?.id
                } else {
                    inferredExpenseCat?.id
                }
            }
        }

        return ParsedQuickEntry(
            amountCentavos = amountCentavos,
            direction = resolvedDirection,
            walletId = matchedWalletId ?: defaultWalletId,
            categoryId = resolvedCategoryId,
            date = matchedDate,
            note = noteTokens.joinToString(" "),
            labelNames = extractedLabels,
        )
    }

    private fun parseAmountToken(token: String): Long? {
        if (!AMOUNT_TOKEN_REGEX.matches(token)) return null
        val cleaned = token
            .removePrefix("₱")
            .removePrefix("P")
            .removePrefix("p")
            .replace(",", "")
        var invalidTerm = false
        val expanded = K_TERM_REGEX.replace(cleaned) { match ->
            val base = match.groupValues[1].toDoubleOrNull()
            if (base == null) {
                invalidTerm = true
                match.value
            } else {
                val pesos = base * 1_000.0
                if (pesos % 1.0 == 0.0) {
                    pesos.toLong().toString()
                } else {
                    String.format(Locale.US, "%.2f", pesos)
                }
            }
        }
        if (invalidTerm) return null
        return AmountExpressionEvaluator.evaluateCentavos(expanded)
    }

    private fun categoryMatchesWord(categoryName: String, word: String): Boolean {
        if (word.length < 3) return false
        val tokens = categoryName.lowercase(Locale.US)
            .split(WORD_SPLIT_REGEX)
            .filter { it.isNotEmpty() }
        return tokens.any { token ->
            token == word || (word.length >= 5 && token.startsWith(word))
        }
    }

    private fun matchExpenseCategory(words: List<String>, categories: List<Category>): Category? {
        if (words.isEmpty()) return null
        // 1. Direct category word match (avoids accidental substring hits like "all" -> "Allowance")
        for (word in words) {
            categories.firstOrNull { categoryMatchesWord(it.name, word) }
                ?.let { return it }
        }
        // 2. Taglish/English keyword hints
        val hintName = when {
            words.any { it in FOOD_KEYWORDS } -> "food"
            words.any { it in FARE_KEYWORDS } -> "fare"
            words.any { it in LOAD_KEYWORDS } -> "load"
            words.any { it in BILLS_KEYWORDS } -> "bill"
            words.any { it in SCHOOL_KEYWORDS } -> "school"
            words.any { it in PERSONAL_KEYWORDS } -> "personal"
            else -> null
        } ?: return null

        return categories.firstOrNull { it.name.lowercase(Locale.US).contains(hintName) }
    }

    private fun matchIncomeCategory(words: List<String>, categories: List<Category>): Category? {
        if (words.isEmpty()) return null
        for (word in words) {
            categories.firstOrNull { categoryMatchesWord(it.name, word) }
                ?.let { return it }
        }
        val hintName = when {
            words.any { it in INCOME_SALARY_KEYWORDS } -> "salary"
            words.any { it in INCOME_ALLOWANCE_KEYWORDS } -> "allowance"
            words.any { it in INCOME_SIDELINE_KEYWORDS } -> "sideline"
            words.any { it in INCOME_GIFT_KEYWORDS } -> "gift"
            else -> null
        } ?: return null

        return categories.firstOrNull { it.name.lowercase(Locale.US).contains(hintName) }
    }
}
