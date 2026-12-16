package dev.ywjang.subnote.domain.subscription

import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.SubscriptionDraft
import java.time.LocalDate

/** 등록·수정 화면에서 사용자가 입력한 그대로의 값. */
data class SubscriptionInput(
    val name: String,
    val amountText: String,
    val cycle: BillingCycle?,
    val billingDate: LocalDate?,
    val paymentMethodLabel: String,
    val memo: String,
)

enum class InputError {
    NAME_BLANK,
    AMOUNT_BLANK,
    AMOUNT_HAS_DECIMAL,
    AMOUNT_NOT_NUMBER,
    AMOUNT_NOT_POSITIVE,
    AMOUNT_TOO_LARGE,
    CYCLE_MISSING,
    DATE_MISSING,
}

sealed interface ValidationResult {
    data class Valid(val draft: SubscriptionDraft) : ValidationResult
    data class Invalid(val errors: Set<InputError>) : ValidationResult
}

object SubscriptionInputValidator {

    /** 금액 상한(원). 합계 계산이 넘치지 않도록 둔다. */
    const val MAX_AMOUNT_WON: Long = 1_000_000_000_000L

    private val integerPattern = Regex("-?\\d+")

    fun validate(input: SubscriptionInput): ValidationResult {
        val errors = mutableSetOf<InputError>()

        val name = input.name.trim()
        if (name.isEmpty()) errors += InputError.NAME_BLANK

        val amount = parseAmount(input.amountText)
        if (amount is AmountParse.Error) errors += amount.error

        if (input.cycle == null) errors += InputError.CYCLE_MISSING
        if (input.billingDate == null) errors += InputError.DATE_MISSING

        if (errors.isNotEmpty()) return ValidationResult.Invalid(errors)

        return ValidationResult.Valid(
            SubscriptionDraft(
                name = name,
                amountWon = (amount as AmountParse.Ok).won,
                cycle = input.cycle!!,
                billingAnchorDate = input.billingDate!!,
                paymentMethodLabel = input.paymentMethodLabel.trim().ifEmpty { null },
                memo = input.memo.trim().ifEmpty { null },
            ),
        )
    }

    private sealed interface AmountParse {
        data class Ok(val won: Long) : AmountParse
        data class Error(val error: InputError) : AmountParse
    }

    private fun parseAmount(text: String): AmountParse {
        // 천 단위 구분 쉼표("17,000")는 허용한다.
        val cleaned = text.trim().replace(",", "")
        return when {
            cleaned.isEmpty() -> AmountParse.Error(InputError.AMOUNT_BLANK)
            cleaned.contains('.') -> AmountParse.Error(InputError.AMOUNT_HAS_DECIMAL)
            !integerPattern.matches(cleaned) -> AmountParse.Error(InputError.AMOUNT_NOT_NUMBER)
            cleaned.startsWith("-") -> AmountParse.Error(InputError.AMOUNT_NOT_POSITIVE)
            else -> {
                val won = cleaned.toLongOrNull()
                when {
                    won == null || won > MAX_AMOUNT_WON -> AmountParse.Error(InputError.AMOUNT_TOO_LARGE)
                    won <= 0L -> AmountParse.Error(InputError.AMOUNT_NOT_POSITIVE)
                    else -> AmountParse.Ok(won)
                }
            }
        }
    }
}
