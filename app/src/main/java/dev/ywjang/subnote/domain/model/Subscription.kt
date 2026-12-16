package dev.ywjang.subnote.domain.model

import java.time.LocalDate

/**
 * 저장된 구독 하나.
 *
 * [billingAnchorDate]는 사용자가 입력한 결제일이다. 결제가 반복되는 기준일로만 쓰며,
 * 실제 "다음 결제일"은 저장하지 않고 읽을 때마다
 * [dev.ywjang.subnote.domain.billing.BillingCalculator]로 계산한다.
 */
data class Subscription(
    val id: Long,
    val name: String,
    val amountWon: Long,
    val cycle: BillingCycle,
    val billingAnchorDate: LocalDate,
    val paymentMethodLabel: String?,
    val memo: String?,
)

/** 아직 id가 없는(저장 전) 구독 내용. */
data class SubscriptionDraft(
    val name: String,
    val amountWon: Long,
    val cycle: BillingCycle,
    val billingAnchorDate: LocalDate,
    val paymentMethodLabel: String?,
    val memo: String?,
)
