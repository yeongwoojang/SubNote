package dev.ywjang.subnote.domain.subscription

import dev.ywjang.subnote.domain.model.BillingCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SubscriptionInputValidatorTest {

    private val valid = SubscriptionInput(
        name = "넷플릭스",
        amountText = "17000",
        cycle = BillingCycle.MONTHLY,
        billingDate = LocalDate.of(2026, 12, 20),
        paymentMethodLabel = "",
        memo = "",
    )

    private fun errorsOf(input: SubscriptionInput): Set<InputError> =
        (SubscriptionInputValidator.validate(input) as ValidationResult.Invalid).errors

    private fun draftOf(input: SubscriptionInput) =
        (SubscriptionInputValidator.validate(input) as ValidationResult.Valid).draft

    @Test
    fun `필수 항목을 모두 채우면 통과`() {
        val draft = draftOf(valid)
        assertEquals("넷플릭스", draft.name)
        assertEquals(17_000L, draft.amountWon)
        assertEquals(BillingCycle.MONTHLY, draft.cycle)
        assertEquals(LocalDate.of(2026, 12, 20), draft.billingAnchorDate)
    }

    @Test
    fun `서비스명이 비면 실패`() {
        assertEquals(setOf(InputError.NAME_BLANK), errorsOf(valid.copy(name = "")))
        assertEquals(setOf(InputError.NAME_BLANK), errorsOf(valid.copy(name = "   ")))
    }

    @Test
    fun `서비스명 앞뒤 공백은 제거`() {
        assertEquals("넷플릭스", draftOf(valid.copy(name = "  넷플릭스 ")).name)
    }

    @Test
    fun `금액이 비면 실패`() {
        assertEquals(setOf(InputError.AMOUNT_BLANK), errorsOf(valid.copy(amountText = " ")))
    }

    @Test
    fun `금액에 소수점이 있으면 실패`() {
        assertEquals(setOf(InputError.AMOUNT_HAS_DECIMAL), errorsOf(valid.copy(amountText = "17000.5")))
        assertEquals(setOf(InputError.AMOUNT_HAS_DECIMAL), errorsOf(valid.copy(amountText = "17000.0")))
    }

    @Test
    fun `금액이 0이거나 음수면 실패`() {
        assertEquals(setOf(InputError.AMOUNT_NOT_POSITIVE), errorsOf(valid.copy(amountText = "0")))
        assertEquals(setOf(InputError.AMOUNT_NOT_POSITIVE), errorsOf(valid.copy(amountText = "-100")))
    }

    @Test
    fun `금액이 숫자가 아니면 실패`() {
        assertEquals(setOf(InputError.AMOUNT_NOT_NUMBER), errorsOf(valid.copy(amountText = "만원")))
        assertEquals(setOf(InputError.AMOUNT_NOT_NUMBER), errorsOf(valid.copy(amountText = "1e3")))
    }

    @Test
    fun `금액이 상한을 넘거나 Long 범위를 넘으면 실패`() {
        val over = (SubscriptionInputValidator.MAX_AMOUNT_WON + 1).toString()
        assertEquals(setOf(InputError.AMOUNT_TOO_LARGE), errorsOf(valid.copy(amountText = over)))
        assertEquals(setOf(InputError.AMOUNT_TOO_LARGE), errorsOf(valid.copy(amountText = "99999999999999999999")))
    }

    @Test
    fun `금액 상한값은 통과`() {
        val max = SubscriptionInputValidator.MAX_AMOUNT_WON
        assertEquals(max, draftOf(valid.copy(amountText = max.toString())).amountWon)
    }

    @Test
    fun `천 단위 쉼표와 앞뒤 공백은 허용`() {
        assertEquals(17_000L, draftOf(valid.copy(amountText = " 17,000 ")).amountWon)
    }

    @Test
    fun `결제 주기가 없으면 실패`() {
        assertEquals(setOf(InputError.CYCLE_MISSING), errorsOf(valid.copy(cycle = null)))
    }

    @Test
    fun `다음 결제일이 없으면 실패`() {
        assertEquals(setOf(InputError.DATE_MISSING), errorsOf(valid.copy(billingDate = null)))
    }

    @Test
    fun `여러 항목이 틀리면 오류를 모두 알려준다`() {
        val errors = errorsOf(SubscriptionInput("", "1.5", null, null, "", ""))
        assertEquals(
            setOf(InputError.NAME_BLANK, InputError.AMOUNT_HAS_DECIMAL, InputError.CYCLE_MISSING, InputError.DATE_MISSING),
            errors,
        )
    }

    @Test
    fun `선택 항목은 비우면 null, 채우면 앞뒤 공백 제거`() {
        val empty = draftOf(valid.copy(paymentMethodLabel = "  ", memo = ""))
        assertNull(empty.paymentMethodLabel)
        assertNull(empty.memo)

        val filled = draftOf(valid.copy(paymentMethodLabel = " 신한카드 ", memo = "가족 공유"))
        assertEquals("신한카드", filled.paymentMethodLabel)
        assertEquals("가족 공유", filled.memo)
    }
}
