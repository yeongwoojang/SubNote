package dev.ywjang.subnote.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 사용자가 입력한 값만 저장한다. 다음 결제일·합계 같은 계산값은 저장하지 않는다.
 */
@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "amount_won") val amountWon: Long,
    /** [dev.ywjang.subnote.domain.model.BillingCycle]의 이름. */
    val cycle: String,
    /** 사용자가 입력한 결제 기준일. [java.time.LocalDate.toEpochDay] 값. */
    @ColumnInfo(name = "billing_anchor_epoch_day") val billingAnchorEpochDay: Long,
    @ColumnInfo(name = "payment_method_label") val paymentMethodLabel: String?,
    val memo: String?,
)
