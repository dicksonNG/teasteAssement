package com.example.teasteassement.feature.profile.domain.group

import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.model.TasteProfile

/**
 * Everyone at the table, merged so the AI picks somewhere that works for ALL diners.
 *
 * @param dinerNicknames "我" first, then friends in the order chosen.
 * @param budgetPerPersonCad the lowest budget at the table; `null` = nobody set a limit.
 * @param sharedCuisines cuisines every diner listed (only meaningful with 2+ diners).
 * @param cuisineFans cuisine → who likes it, most popular first (for attribution).
 */
data class GroupDiningContext(
    val dinerNicknames: List<String>,
    val dietaryRestrictions: Set<DietaryRestriction>,
    val dislikes: List<String>,
    val maxSpiceLevel: SpicyLevel,
    val budgetPerPersonCad: Int?,
    val sharedCuisines: List<String>,
    val cuisineFans: List<Pair<String, List<String>>>,
) {
    val dinerCount: Int get() = dinerNicknames.size

    /** e.g. "大家都鍾意：粵菜、日本菜", or who likes what when nothing overlaps. */
    val cuisineSummary: String
        get() = when {
            sharedCuisines.isNotEmpty() -> "大家都鍾意：${sharedCuisines.joinToString("、")}"
            cuisineFans.isEmpty() -> "大家未講鍾意咩菜系"
            else -> "冇一款菜系係全部人都鍾意；" +
                cuisineFans.take(4).joinToString("；") { (cuisine, fans) -> "$cuisine（${fans.joinToString("、")}）" }
        }
}

/**
 * Pure merge rules for a group meal:
 * - dietary restrictions and dislikes: **union** — nobody is served something they avoid;
 * - spice tolerance and per-person budget: **minimum** across diners;
 * - cuisines: those everyone shares, plus who likes each one.
 */
object GroupTasteMerger {
    const val ME = "我"

    fun merge(me: TasteProfile, friends: List<FriendProfile>): GroupDiningContext {
        val diners = listOf(ShareableTasteProfile.from(me, nickname = ME)) +
            friends.map { it.profile.copy(nickname = it.nickname) }

        val cuisineFans = linkedMapOf<String, MutableList<String>>()
        diners.forEach { diner ->
            diner.favoriteCuisines.distinct().forEach { cuisine ->
                cuisineFans.getOrPut(cuisine) { mutableListOf() } += diner.nickname
            }
        }
        val shared = if (diners.size < 2) emptyList() else
            cuisineFans.filterValues { it.size == diners.size }.keys.toList()

        return GroupDiningContext(
            dinerNicknames = diners.map { it.nickname },
            dietaryRestrictions = diners.flatMap { it.dietaryRestrictions }.sortedBy { it.ordinal }.toSet(),
            dislikes = diners.flatMap { it.dislikes }.map(String::trim).filter(String::isNotEmpty).distinct(),
            maxSpiceLevel = diners.minOf { it.maxSpiceLevel },
            budgetPerPersonCad = diners.mapNotNull { it.budgetPerPersonCad }.minOrNull(),
            sharedCuisines = shared,
            // Stable sort: most fans first, ties keep first-mentioned order.
            cuisineFans = cuisineFans.entries.sortedByDescending { it.value.size }.map { it.key to it.value.toList() },
        )
    }
}
