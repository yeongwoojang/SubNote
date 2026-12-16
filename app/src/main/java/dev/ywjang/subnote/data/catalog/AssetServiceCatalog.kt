package dev.ywjang.subnote.data.catalog

import android.content.Context
import dev.ywjang.subnote.domain.catalog.CatalogService
import dev.ywjang.subnote.domain.catalog.ServiceCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 앱에 포함된 `catalog.json`을 한 번만 읽어 메모리에 둔다. */
class AssetServiceCatalog(
    private val context: Context,
    private val fileName: String = FILE_NAME,
) : ServiceCatalog {

    private val mutex = Mutex()
    private var cached: List<CatalogService>? = null

    override suspend fun services(): List<CatalogService> = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) {
            val json = context.assets.open(fileName).bufferedReader().use { it.readText() }
            CatalogJsonParser.parse(json)
        }.also { cached = it }
    }

    companion object {
        const val FILE_NAME = "catalog.json"
    }
}
