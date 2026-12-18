// Package declaration: places MapLibre map style builders inside `mapping`.
package com.example.fieldnav.mapping

// AppConstants gives the default OpenStreetMap tile URL (`https://tile.openstreetmap.org/{z}/{x}/{y}.png`).
import com.example.fieldnav.core.constants.AppConstants
// Domain enums tell MapLibre which visual theme and online/offline tile mode is active.
import com.example.fieldnav.domain.models.CockpitThemeMode
import com.example.fieldnav.domain.models.MapStyleMode

/**
 * Configures MapLibre basemap styles without paid API keys.
 *
 * How MapLibre styling works (for non-Android developers):
 * MapLibre expects a JSON blueprint describing "sources" (where map tiles come from)
 * and "layers" (how to draw background colors & satellite/road tiles).
 * Later, `MapLibreMapView` adds our GeoJSON field polygons, swaths, and tractor icon on top!
 */
object MapStyleConfig {

    const val DEFAULT_OSM_TILE_URL = AppConstants.Map.DEFAULT_OSM_TILE_URL

    /** Picks either online OpenStreetMap tiles or the local offline-safe canvas background. */
    fun buildStyleJson(
        mode: MapStyleMode,
        themeMode: CockpitThemeMode = CockpitThemeMode.IOS_DAYLIGHT,
        tileUrlTemplate: String = DEFAULT_OSM_TILE_URL
    ): String {
        val bgHex = when (themeMode) {
            CockpitThemeMode.IOS_DAYLIGHT -> "#ECEFE8"
            CockpitThemeMode.CARPLAY_DARK -> "#101720"
            CockpitThemeMode.TITANIUM_SAGE -> "#EFECE4"
        }
        return when (mode) {
            MapStyleMode.OSM_ONLINE -> buildOsmRasterStyleJson(
                tileUrlTemplate = tileUrlTemplate.ifBlank { DEFAULT_OSM_TILE_URL },
                fallbackBgHex = bgHex
            )
            MapStyleMode.OFFLINE_FALLBACK -> buildOfflineFallbackStyleJson(bgHex)
        }
    }

    /** Builds a MapLibre v8 style JSON with OpenStreetMap raster tiles and zero fade lag. */
    fun buildOsmRasterStyleJson(
        tileUrlTemplate: String,
        fallbackBgHex: String = "#ECEFE8"
    ): String {
        val escapedUrl = tileUrlTemplate.replace("\"", "\\\"")
        return """
            {
              "version": 8,
              "name": "FieldNav OSM Daylight",
              "sources": {
                "osm-raster": {
                  "type": "raster",
                  "tiles": ["$escapedUrl"],
                  "tileSize": 256,
                  "attribution": "© OpenStreetMap contributors"
                }
              },
              "layers": [
                {
                  "id": "offline-canvas-bg",
                  "type": "background",
                  "paint": {
                    "background-color": "$fallbackBgHex"
                  }
                },
                {
                  "id": "osm-raster-layer",
                  "type": "raster",
                  "source": "osm-raster",
                  "minzoom": 0,
                  "maxzoom": 19,
                  "paint": {
                    "raster-opacity": 0.85,
                    "raster-fade-duration": 0
                  }
                }
              ]
            }
        """.trimIndent()
    }

    /** Builds a 100% offline background style so GeoJSON fields & guidance stay sharp with no internet. */
    fun buildOfflineFallbackStyleJson(bgHex: String = "#ECEFE8"): String = """
        {
          "version": 8,
          "name": "FieldNav Offline Grid",
          "sources": {},
          "layers": [
            {
              "id": "offline-canvas-bg",
              "type": "background",
              "paint": {
                "background-color": "$bgHex"
              }
            }
          ]
        }
    """.trimIndent()
}
