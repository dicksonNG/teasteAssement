package com.example.teasteassement.feature.chat.data.remote.mock

import com.example.teasteassement.feature.chat.data.remote.dto.AssistantReplyDto
import com.example.teasteassement.feature.chat.data.remote.dto.RestaurantSuggestionDto

/**
 * DEBUG-ONLY sample replies used when Gemini is unavailable, so the UI pipeline
 * (enrichment → Room → cards → detail/map) can be exercised end to end.
 *
 * Restaurant names are fictional and marked 示範; addresses are real Metro Vancouver
 * landmarks (malls / streets) so the platform geocoder has something real to verify.
 * One entry deliberately uses a fake street to show the 未核實 state.
 */
class MockAssistantReplies {

    fun replyFor(userText: String): AssistantReplyDto {
        val text = userText.lowercase()
        return when {
            listOf("湯麵", "拉麵", "麵", "noodle", "ramen", "攰").any(text::contains) -> noodles()
            listOf("日本", "壽司", "sushi", "japanese", "coquitlam").any(text::contains) -> japanese()
            else -> lightAndCheap()
        }
    }

    private fun noodles() = AssistantReplyDto(
        reply = "$BANNER 攰嘅時候飲啖熱湯真係好舒服 🍜 幫你揀咗三間湯麵，由濃郁豚骨到清啲嘅越南粉都有，睇下邊間啱心水！",
        restaurants = listOf(
            RestaurantSuggestionDto(
                name = "示範拉麵屋 Demo Ramen House",
                cuisine = "日式拉麵",
                district = "Vancouver (West End)",
                address = "788 Denman St, Vancouver, BC",
                priceRange = "\$18–\$28 CAD",
                rating = 4.4,
                signatureDishes = listOf("濃厚豚骨拉麵", "溏心蛋", "日式炸雞"),
                reviewSummary = "食客最讚湯底夠濃、叉燒入口即溶，凍天排隊都值得。",
                reason = "你話今日好攰，熱辣辣豚骨湯最暖胃；價錢又喺你預算之內。",
            ),
            RestaurantSuggestionDto(
                name = "示範米線小館 Demo Noodle Bar",
                cuisine = "雲南米線",
                district = "Richmond",
                address = "4151 Hazelbridge Way, Richmond, BC",
                priceRange = "\$15–\$22 CAD",
                rating = 4.2,
                signatureDishes = listOf("過橋米線", "酸辣米線", "炸雲吞"),
                reviewSummary = "湯底清甜、配料多，好多人話好似返咗香港食米線。",
                reason = "可以揀唔辣湯底，啱你嘅食辣程度，坐得又舒服。",
            ),
            RestaurantSuggestionDto(
                name = "示範越南粉 Demo Pho",
                cuisine = "越南菜",
                district = "Burnaby (Metrotown)",
                address = "4700 Kingsway, Burnaby, BC",
                priceRange = "\$14–\$20 CAD",
                rating = 4.1,
                signatureDishes = listOf("生熟牛河", "越式春卷", "越式凍咖啡"),
                reviewSummary = "湯底清而唔寡，份量大，抵食。",
                reason = "想清淡啲又暖身，越南粉係好選擇，又唔貴。",
            ),
        ),
    )

    private fun japanese() = AssistantReplyDto(
        reply = "$BANNER Coquitlam 一帶都有唔少日本嘢㗎 🍣 幫你揀咗兩間比較穩陣嘅，仲有一間我唔太肯定地址，記得睇下有冇「已核實」。",
        restaurants = listOf(
            RestaurantSuggestionDto(
                name = "示範壽司 Demo Sushi Coquitlam",
                cuisine = "日本菜",
                district = "Coquitlam",
                address = "2929 Barnet Hwy, Coquitlam, BC",
                priceRange = "\$25–\$45 CAD",
                rating = 4.5,
                signatureDishes = listOf("三文魚刺身", "炙燒壽司拼盤", "海膽手卷"),
                reviewSummary = "魚生新鮮、刀工靚，週末要訂位。",
                reason = "你鍾意日本菜，呢度嘅刺身質素高，價錢喺中等預算。",
            ),
            RestaurantSuggestionDto(
                name = "示範居酒屋 Demo Izakaya",
                cuisine = "日本居酒屋",
                district = "Burnaby (Lougheed)",
                address = "9855 Austin Ave, Burnaby, BC",
                priceRange = "\$30–\$50 CAD",
                rating = 4.3,
                signatureDishes = listOf("燒雞串", "明太子玉子燒", "柚子梳打"),
                reviewSummary = "氣氛輕鬆，串燒火候好，啱同朋友傾偈。",
                reason = "離 Coquitlam 唔遠，坐得舒服，唔使排長龍。",
            ),
            RestaurantSuggestionDto(
                name = "示範丼飯小店 Demo Donburi",
                cuisine = "日式丼飯",
                district = "Coquitlam",
                address = "88 Imaginary Lane, Atlantis",
                priceRange = "\$16–\$24 CAD",
                rating = 4.0,
                signatureDishes = listOf("吉列豬扒丼", "親子丼"),
                reviewSummary = "份量足、出餐快，啱一個人食。",
                reason = "想快快食個飯就啱，不過地址我唔肯定，出發前要查下。",
            ),
        ),
    )

    private fun lightAndCheap() = AssistantReplyDto(
        reply = "$BANNER 想食清淡又唔貴？港式粥麵同茶餐廳就最啱啦 😋",
        restaurants = listOf(
            RestaurantSuggestionDto(
                name = "示範粥麵家 Demo Congee House",
                cuisine = "港式粥麵",
                district = "Richmond",
                address = "6551 No. 3 Rd, Richmond, BC",
                priceRange = "\$12–\$20 CAD",
                rating = 4.2,
                signatureDishes = listOf("皮蛋瘦肉粥", "鮮蝦雲吞麵", "炸兩"),
                reviewSummary = "粥底綿滑、雲吞大粒，好有香港味道。",
                reason = "清淡少油，價錢又平，啱你今日嘅心情。",
            ),
            RestaurantSuggestionDto(
                name = "示範茶餐廳 Demo Cha Chaan Teng",
                cuisine = "港式茶餐廳",
                district = "Burnaby (Metrotown)",
                address = "4700 Kingsway, Burnaby, BC",
                priceRange = "\$13–\$22 CAD",
                rating = 4.0,
                signatureDishes = listOf("沙嗲牛肉麵", "菠蘿油", "凍檸茶"),
                reviewSummary = "地道港式味道，奶茶夠滑，下午茶時段好抵。",
                reason = "想輕鬆食個 tea 又唔使破費，呢間最啱。",
            ),
        ),
    )

    private companion object {
        const val BANNER = "🧪【示範模式｜AI 伺服器太繁忙】以下係測試用示範資料，餐廳名係虛構，地址係真實地標。\n"
    }
}
