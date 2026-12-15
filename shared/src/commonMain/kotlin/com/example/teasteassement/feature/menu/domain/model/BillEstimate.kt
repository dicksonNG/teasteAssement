package com.example.teasteassement.feature.menu.domain.model

import kotlin.math.roundToLong

/**
 * Metro Vancouver restaurant bill: 5% GST on food (BC PST doesn't apply to restaurant food,
 * but 10% PST does apply to alcohol), plus a 15–18% tip customarily calculated on the
 * pre-tax subtotal. Rounded to cents so the UI never shows floating-point noise.
 */
data class BillEstimate(
    val subtotalCad: Double,
    val gstCad: Double,
    val tipLowCad: Double,
    val tipHighCad: Double,
    val totalLowCad: Double,
    val totalHighCad: Double,
) {
    /** "$70.35 – $72.45（已計 5% GST + 15–18% 小費）" */
    val summary: String
        get() = "${formatCad(totalLowCad)} – ${formatCad(totalHighCad)}（已計 5% GST + 15–18% 小費）"

    companion object {
        const val GST_RATE = 0.05
        const val TIP_LOW_RATE = 0.15
        const val TIP_HIGH_RATE = 0.18

        fun fromSubtotal(subtotalCad: Double): BillEstimate {
            val subtotal = cents(subtotalCad)
            val gst = cents(subtotal * GST_RATE)
            val tipLow = cents(subtotal * TIP_LOW_RATE)
            val tipHigh = cents(subtotal * TIP_HIGH_RATE)
            return BillEstimate(
                subtotalCad = subtotal,
                gstCad = gst,
                tipLowCad = tipLow,
                tipHighCad = tipHigh,
                totalLowCad = cents(subtotal + gst + tipLow),
                totalHighCad = cents(subtotal + gst + tipHigh),
            )
        }

        /** Sum of priced dishes; null when no dish has a readable price. */
        fun forDishes(dishes: List<RecommendedDish>): BillEstimate? {
            val prices = dishes.mapNotNull { it.estimatedPriceCad }.filter { it > 0 }
            return if (prices.isEmpty()) null else fromSubtotal(prices.sum())
        }

        private fun cents(amount: Double): Double = (amount * 100).roundToLong() / 100.0
    }
}

/** "$7.50", "$12.00". */
fun formatCad(amount: Double): String {
    val cents = (amount * 100).roundToLong()
    val dollars = cents / 100
    val remainder = (cents % 100).toString().padStart(2, '0')
    return "\$$dollars.$remainder"
}
