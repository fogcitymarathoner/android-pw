package com.example.pw

import java.util.Locale

data class PwEntity(
    val id: String? = null,
    val vendor: String = "",
    val account: String = "",
    val pw: String = "",
    val memo: String = ""
)

fun getAccountSuggestions(
    records: List<PwEntity>,
    query: String,
    maxSuggestions: Int = 6,
    defaultAccount: String = ""
): List<String> {
    if (maxSuggestions <= 0) return emptyList()

    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val counts = linkedMapOf<String, Pair<String, Int>>()

    (records.asSequence().map { it.account } + sequenceOf(defaultAccount))
        .map(String::trim)
        .filter(String::isNotEmpty)
        .forEach { account ->
            val key = account.lowercase(Locale.ROOT)
            val current = counts[key]
            counts[key] = if (current == null) account to 1 else current.first to current.second + 1
        }

    return counts.entries
        .filter { (key, _) ->
            key.startsWith(normalizedQuery) && key != normalizedQuery
        }
        .sortedWith(
            compareByDescending<Map.Entry<String, Pair<String, Int>>> { it.value.second }
                .thenBy { it.value.first.lowercase(Locale.ROOT) }
        )
        .take(maxSuggestions)
        .map { it.value.first }
}
