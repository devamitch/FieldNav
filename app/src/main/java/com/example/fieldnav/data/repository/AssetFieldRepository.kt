// Package declaration: places local data source loaders inside `data.repository`.
package com.example.fieldnav.data.repository

// Android Context gives read access to bundled files inside `app/src/main/assets/`.
import android.content.Context
// Domain & GeoJSON parser models.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.geo.GeoJsonParseResult
import com.example.fieldnav.geo.GeoJsonParser
// Coroutines Dispatchers.IO moves file reading onto a background worker thread so the UI stays smooth.
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads bundled `.geojson` field maps from `assets/fields/` on an IO background thread.
 * Uses simple function parameters (`assetLoader`, `assetListProvider`) so unit tests can pass
 * fake strings without needing a real Android phone!
 */
class AssetFieldRepository(
    private val assetLoader: suspend (String) -> String,
    private val assetListProvider: suspend () -> List<String>
) : FieldRepository {

    /** Convenience Android constructor that reads `.geojson` files directly from the APK assets folder. */
    constructor(context: Context) : this(
        assetLoader = { fileName ->
            context.assets.open("fields/$fileName").bufferedReader().use { it.readText() }
        },
        assetListProvider = {
            context.assets.list("fields")?.filter { it.endsWith(".geojson", ignoreCase = true) }?.sorted()
                ?: emptyList()
        }
    )

    /** Reads and validates every bundled GeoJSON field file without crashing if one file has an error. */
    override suspend fun loadAvailableFields(): FieldLoadResult = withContext(Dispatchers.IO) {
        val files = runCatching { assetListProvider() }.getOrElse { emptyList() }
        val fields = mutableListOf<FieldBoundary>()
        val warnings = mutableListOf<String>()

        for (fileName in files) {
            val rawJson = runCatching { assetLoader(fileName) }.getOrElse { err ->
                warnings.add("Failed reading $fileName: ${err.message}")
                continue
            }
            when (val parsed = GeoJsonParser.parseFieldBoundary(rawJson, assetFileName = fileName)) {
                is GeoJsonParseResult.Success -> fields.add(parsed.field)
                is GeoJsonParseResult.Error -> warnings.add("$fileName: ${parsed.reason}")
            }
        }
        FieldLoadResult(fields = fields, warnings = warnings)
    }
}
