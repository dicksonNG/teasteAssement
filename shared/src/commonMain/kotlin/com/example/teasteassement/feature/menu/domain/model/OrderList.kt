package com.example.teasteassement.feature.menu.domain.model

/**
 * Text the user can copy and show (or read) to the server. Original menu names come first,
 * since staff may not read Chinese.
 */
fun MenuAnalysisResult.toOrderListText(partySize: Int): String = buildString {
    appendLine("點菜清單 Order list（$partySize 位 / party of $partySize）")
    recommendedDishes.forEachIndexed { index, dish ->
        append("${index + 1}. ${dish.originalName}")
        if (dish.cantoneseName.isNotBlank() && dish.cantoneseName != dish.originalName) append("（${dish.cantoneseName}）")
        dish.estimatedPriceCad?.let { append(" – ${formatCad(it)}") }
        appendLine()
    }
    bill?.let {
        appendLine()
        appendLine("小計 Subtotal: ${formatCad(it.subtotalCad)}")
        append("連稅及小費 With GST + tip: ${formatCad(it.totalLowCad)} – ${formatCad(it.totalHighCad)}")
    }
}.trim()
