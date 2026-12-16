package dev.ywjang.subnote.domain.catalog

/** 내장 서비스 카탈로그. 읽기 전용이다. */
interface ServiceCatalog {
    suspend fun services(): List<CatalogService>
}
