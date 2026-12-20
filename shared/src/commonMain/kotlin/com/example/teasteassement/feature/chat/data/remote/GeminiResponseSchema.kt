package com.example.teasteassement.feature.chat.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Gemini Structured Output schema (OpenAPI subset) mirroring
 * [com.example.teasteassement.feature.chat.data.remote.dto.AssistantReplyDto].
 */
internal object GeminiResponseSchema {
    private val restaurantFields = listOf(
        "name", "cuisine", "district", "address", "priceRange",
        "rating", "signatureDishes", "reviewSummary", "reason",
    )

    val assistantReply: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        putJsonObject("properties") {
            putJsonObject("isOffTopic") {
                put("type", "BOOLEAN")
                put(
                    "description",
                    "true ONLY if the message is clearly unrelated to food or dining (e.g. coding, homework, translation). " +
                        "Follow-ups about recommended restaurants (parking, transit, hours, price, ambience), " +
                        "anything referring to earlier turns, and greetings or thanks are on-topic: false. When unsure: false.",
                )
            }
            putJsonObject("reply") {
                put("type", "STRING")
                put("description", "Warm, natural Hong Kong Cantonese (廣東話) reply to the user.")
            }
            putJsonObject("restaurants") {
                put("type", "ARRAY")
                put("description", "1-3 real Metro Vancouver, BC restaurant suggestions; empty when not recommending or off-topic.")
                putJsonObject("items") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        stringProp("name", "Official restaurant name exactly as listed on Google Maps")
                        stringProp("cuisine", "Cuisine category in Cantonese, e.g. 日本菜、港式")
                        stringProp("district", "Metro Vancouver city or neighbourhood, e.g. Coquitlam, Burnaby, Richmond, Vancouver")
                        stringProp("address", "Full street address incl. city, BC, e.g. 1234 Example St, Coquitlam, BC")
                        stringProp("priceRange", "Estimated per-person price in CAD, e.g. \$20–\$35 CAD")
                        putJsonObject("rating") {
                            put("type", "NUMBER")
                            put("description", "Estimated public rating out of 5")
                            put("nullable", true)
                        }
                        putJsonObject("signatureDishes") {
                            put("type", "ARRAY")
                            put("description", "2-4 recommended menu items")
                            putJsonObject("items") { put("type", "STRING") }
                        }
                        stringProp("reviewSummary", "1-2 sentences in Cantonese on what diners love about it")
                        stringProp("reason", "Personalised Cantonese explanation of why it matches the user's taste profile")
                    }
                    putJsonArray("required") {
                        listOf("name", "cuisine", "district", "address", "priceRange", "signatureDishes", "reviewSummary", "reason")
                            .forEach { add(it) }
                    }
                    putJsonArray("propertyOrdering") { restaurantFields.forEach { add(it) } }
                }
            }
        }
        putJsonArray("required") { add("isOffTopic"); add("reply"); add("restaurants") }
        // isOffTopic first: the model commits to the verdict before writing anything long.
        putJsonArray("propertyOrdering") { add("isOffTopic"); add("reply"); add("restaurants") }
    }

    private fun JsonObjectBuilder.stringProp(name: String, description: String) {
        putJsonObject(name) {
            put("type", "STRING")
            put("description", description)
        }
    }
}
