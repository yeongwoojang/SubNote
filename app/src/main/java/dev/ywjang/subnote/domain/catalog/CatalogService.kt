package dev.ywjang.subnote.domain.catalog

/** 앱에 미리 담긴 서비스 하나. [aliases]는 검색에만 쓴다(예: 영문 이름). */
data class CatalogService(
    val name: String,
    val aliases: List<String> = emptyList(),
)
