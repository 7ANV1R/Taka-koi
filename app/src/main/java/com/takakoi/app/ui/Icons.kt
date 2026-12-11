package com.takakoi.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.composables.icons.lucide.R

/** The app's one icon family: Lucide line icons. */
object Lu {
    @Composable private fun v(id: Int) = ImageVector.vectorResource(id)
    val House @Composable get() = v(R.drawable.lucide_ic_house)
    val Receipt @Composable get() = v(R.drawable.lucide_ic_receipt_text)
    val Chart @Composable get() = v(R.drawable.lucide_ic_chart_no_axes_column)
    val Card @Composable get() = v(R.drawable.lucide_ic_credit_card)
    val Settings @Composable get() = v(R.drawable.lucide_ic_settings)
    val Bank @Composable get() = v(R.drawable.lucide_ic_landmark)
    val Wallet @Composable get() = v(R.drawable.lucide_ic_wallet)
    val Back @Composable get() = v(R.drawable.lucide_ic_arrow_left)
    val Forward @Composable get() = v(R.drawable.lucide_ic_arrow_right)
    val Prev @Composable get() = v(R.drawable.lucide_ic_chevron_left)
    val Next @Composable get() = v(R.drawable.lucide_ic_chevron_right)
    val Transfer @Composable get() = v(R.drawable.lucide_ic_arrow_left_right)
    val Out @Composable get() = v(R.drawable.lucide_ic_arrow_up_right)
    val In @Composable get() = v(R.drawable.lucide_ic_arrow_down_left)
    val Check @Composable get() = v(R.drawable.lucide_ic_circle_check)
    val Clock @Composable get() = v(R.drawable.lucide_ic_clock)
    val Sync @Composable get() = v(R.drawable.lucide_ic_refresh_cw)
    val Filter @Composable get() = v(R.drawable.lucide_ic_sliders_horizontal)
    val Close @Composable get() = v(R.drawable.lucide_ic_x)
    val Search @Composable get() = v(R.drawable.lucide_ic_search)
    val Edit @Composable get() = v(R.drawable.lucide_ic_pencil)
    val Plus @Composable get() = v(R.drawable.lucide_ic_plus)
    val Link @Composable get() = v(R.drawable.lucide_ic_link)
    val Unlink @Composable get() = v(R.drawable.lucide_ic_unlink)
    val Up @Composable get() = v(R.drawable.lucide_ic_trending_up)
    val Down @Composable get() = v(R.drawable.lucide_ic_trending_down)
    val Info @Composable get() = v(R.drawable.lucide_ic_info)
    val Message @Composable get() = v(R.drawable.lucide_ic_message_square_text)
}

@Composable
fun categoryIcon(id: String?): ImageVector = ImageVector.vectorResource(
    when (id) {
        "food" -> R.drawable.lucide_ic_utensils
        "groceries" -> R.drawable.lucide_ic_shopping_cart
        "transport" -> R.drawable.lucide_ic_bus
        "mobile" -> R.drawable.lucide_ic_smartphone
        "bills" -> R.drawable.lucide_ic_zap
        "shopping" -> R.drawable.lucide_ic_shopping_bag
        "health" -> R.drawable.lucide_ic_heart_pulse
        "subscriptions" -> R.drawable.lucide_ic_tv
        "cash" -> R.drawable.lucide_ic_banknote
        "loan" -> R.drawable.lucide_ic_hand_coins
        "fee" -> R.drawable.lucide_ic_percent
        "send" -> R.drawable.lucide_ic_send
        "salary" -> R.drawable.lucide_ic_briefcase
        "received" -> R.drawable.lucide_ic_arrow_down_left
        "refund" -> R.drawable.lucide_ic_gift
        "savings" -> R.drawable.lucide_ic_piggy_bank
        "other", "other_income" -> R.drawable.lucide_ic_receipt
        null -> R.drawable.lucide_ic_circle_question_mark
        else -> R.drawable.lucide_ic_tag
    },
)

@Composable
fun accountIcon(kind: com.takakoi.app.core.AccountKind): ImageVector = when (kind) {
    com.takakoi.app.core.AccountKind.BANK -> Lu.Bank
    com.takakoi.app.core.AccountKind.CREDIT_CARD -> Lu.Card
    com.takakoi.app.core.AccountKind.WALLET -> Lu.Wallet
}
