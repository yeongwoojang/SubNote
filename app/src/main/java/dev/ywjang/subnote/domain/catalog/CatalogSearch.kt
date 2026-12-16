package dev.ywjang.subnote.domain.catalog

import java.util.Locale

/** 서비스명 입력값과 일치하는 카탈로그 후보를 찾는다. */
object CatalogSearch {

    const val DEFAULT_LIMIT = 8

    /**
     * 대소문자와 공백을 무시하고, 이름이나 별칭에 [query]가 들어 있는 서비스의 이름을 돌려준다.
     * 이름이나 별칭이 [query]로 시작하는 서비스를 먼저, 그다음은 카탈로그 순서대로 둔다.
     * [query]가 비었거나 어떤 서비스 이름과 정확히 같으면 후보를 보여줄 필요가 없으므로 빈 목록이다.
     */
    fun suggest(catalog: List<CatalogService>, query: String, limit: Int = DEFAULT_LIMIT): List<String> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        if (catalog.any { normalize(it.name) == q }) return emptyList()

        return catalog
            .mapNotNull { service ->
                val keys = (listOf(service.name) + service.aliases).map(::normalize)
                when {
                    keys.any { it.startsWith(q) } -> service.name to 0
                    keys.any { it.contains(q) } -> service.name to 1
                    else -> null
                }
            }
            .sortedBy { it.second } // 안정 정렬이라 같은 순위 안에서는 카탈로그 순서를 지킨다.
            .map { it.first }
            .distinct()
            .take(limit)
    }

    private fun normalize(text: String): String =
        text.lowercase(Locale.ROOT).filterNot { it.isWhitespace() }
}
