package dev.ywjang.subnote.testing

import dev.ywjang.subnote.domain.catalog.CatalogService
import dev.ywjang.subnote.domain.catalog.ServiceCatalog

class FakeServiceCatalog(
    private val services: List<CatalogService> = emptyList(),
    private val failure: Throwable? = null,
) : ServiceCatalog {
    override suspend fun services(): List<CatalogService> {
        failure?.let { throw it }
        return services
    }
}
