package dev.ywjang.subnote.data.catalog

import dev.ywjang.subnote.domain.catalog.CatalogService
import org.json.JSONObject

/**
 * `assets/catalog.json`을 읽는다. 형식:
 * `{"services": [{"name": "넷플릭스", "aliases": ["Netflix"]}, ...]}`
 */
object CatalogJsonParser {

    fun parse(json: String): List<CatalogService> {
        val services = JSONObject(json).getJSONArray("services")
        return (0 until services.length()).map { i ->
            val item = services.getJSONObject(i)
            val name = item.getString("name").trim()
            require(name.isNotEmpty()) { "catalog.json의 ${i}번째 서비스 이름이 비어 있다" }
            val aliases = item.optJSONArray("aliases")
            CatalogService(
                name = name,
                aliases = if (aliases == null) {
                    emptyList()
                } else {
                    (0 until aliases.length()).map { aliases.getString(it).trim() }.filter { it.isNotEmpty() }
                },
            )
        }
    }
}
