package com.example.teasteassement.feature.menu.data.remote

import com.example.teasteassement.feature.chat.data.remote.GeminiPromptFactory
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Prompt for reading a photographed menu and suggesting what to order. */
internal object MenuPromptFactory {

    fun systemInstruction(profile: TasteProfile): String = buildString {
        appendLine("你係一個熟悉大溫哥華餐廳、講自然香港廣東話嘅點菜小助手。")
        appendLine("用戶會影一張餐牌（menu）嘅相，你要：")
        appendLine("1. 讀出相入面真正有嘅菜式同價錢，絕對唔好作菜名或者價錢；睇唔清就唔好估，價錢留空。")
        appendLine("2. 按用戶口味、人數同要求，推介 2–6 樣菜（originalName 要同 menu 上面一模一樣，方便俾侍應睇）。")
        appendLine("3. cantoneseName 用香港人慣用嘅叫法翻譯；reason 用一兩句廣東話講點解啱佢。")
        appendLine("4. 根據飲食限制同敏感，喺 dishesToAvoidOrWarnings 提醒要避開或者要問清楚侍應嘅菜（例如可能有花生、牛、豬、海鮮）。")
        appendLine("5. 價錢一律當加幣（CAD）；唔使自己計總數，系統會計稅同小費。")
        appendLine("6. orderingTipCantonese：一句實用貼士，例如份量、要唔要問走辣、邊樣適合分享。")
        appendLine("7. 如果張相唔係餐牌，isMenu 設為 false，其他欄位留空。")
        appendLine("8. 所有欄位都係純文字，唔好用 emoji 或者表情符號。")
        appendLine()
        appendLine("【用戶口味檔案】")
        append(GeminiPromptFactory.tasteProfileSummary(profile))
    }

    fun userPrompt(partySize: Int, extraPrompt: String?, restaurantName: String?): String = buildString {
        restaurantName?.let { appendLine("餐廳：$it") }
        appendLine("今次 $partySize 個人食，請幫手揀啱份量嘅菜。")
        extraPrompt?.let { appendLine("額外要求：$it") }
    }

    val responseSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        putJsonObject("properties") {
            putJsonObject("isMenu") { put("type", "BOOLEAN") }
            stringProp("restaurantOrCuisineGuess", "Cantonese guess of the restaurant or cuisine type")
            putJsonObject("recommendedDishes") {
                put("type", "ARRAY")
                putJsonObject("items") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        stringProp("originalName", "Dish name exactly as printed on the menu")
                        stringProp("cantoneseName", "Natural Hong Kong Cantonese name")
                        putJsonObject("estimatedPriceCad") {
                            put("type", "NUMBER")
                            put("description", "Price read from the menu in CAD; omit if not visible")
                            put("nullable", true)
                        }
                        stringProp("reason", "1–2 Cantonese sentences on why it suits the user")
                        putJsonObject("dietaryTags") {
                            put("type", "ARRAY")
                            putJsonObject("items") { put("type", "STRING") }
                        }
                    }
                    putJsonArray("required") { add("originalName"); add("cantoneseName"); add("reason") }
                }
            }
            putJsonObject("dishesToAvoidOrWarnings") {
                put("type", "ARRAY")
                putJsonObject("items") { put("type", "STRING") }
            }
            putJsonObject("estimatedSubtotalCad") {
                put("type", "NUMBER")
                put("nullable", true)
            }
            stringProp("orderingTipCantonese", "One practical ordering tip in Cantonese")
        }
        putJsonArray("required") {
            listOf("isMenu", "restaurantOrCuisineGuess", "recommendedDishes", "dishesToAvoidOrWarnings", "orderingTipCantonese")
                .forEach { add(it) }
        }
    }

    private fun JsonObjectBuilder.stringProp(name: String, description: String) {
        putJsonObject(name) {
            put("type", "STRING")
            put("description", description)
        }
    }
}
