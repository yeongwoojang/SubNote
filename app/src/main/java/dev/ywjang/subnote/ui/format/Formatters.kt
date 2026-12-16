package dev.ywjang.subnote.ui.format

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.ywjang.subnote.R
import dev.ywjang.subnote.domain.model.BillingCycle
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormatter = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN)

fun formatDate(date: LocalDate): String = date.format(dateFormatter)

/** 천 단위 구분 쉼표를 넣은 숫자(예: 13,500). */
fun groupedNumber(amountWon: Long): String = NumberFormat.getNumberInstance(Locale.KOREA).format(amountWon)

@Composable
fun formatWon(amountWon: Long): String = stringResource(R.string.amount_won, groupedNumber(amountWon))

@get:StringRes
val BillingCycle.labelRes: Int
    get() = when (this) {
        BillingCycle.WEEKLY -> R.string.cycle_weekly
        BillingCycle.MONTHLY -> R.string.cycle_monthly
        BillingCycle.YEARLY -> R.string.cycle_yearly
    }
