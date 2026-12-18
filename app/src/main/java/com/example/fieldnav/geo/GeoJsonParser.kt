// Package declaration: places GeoJSON file reading & writing inside our `geo` folder.
package com.example.fieldnav.geo

// Domain models: clean Kotlin objects used throughout the app UI and math engine.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidancePlan
// Java Locale.US forces decimal points (13.14) instead of commas (13,14) on European phones.
import java.util.Locale

/**
 * Raw GeoJSON DTOs (Data Transfer Objects) kept strictly separate from app domain models.
 * Why: GeoJSON stores coordinates backwards compared to GPS (`[longitude, latitude]`).
 * Translating DTO -> Domain at the doorway prevents coordinate-swapping bugs everywhere else.
 */
data class GeoJsonPolygonDto(
    val rings: List<List<Pair<Double, Double>>>
)

data class GeoJsonFeatureDto(
    val id: String?,
    val properties: Map<String, String>,
    val geometryType: String,
    val polygon: GeoJsonPolygonDto?
)

/**
 * Sealed result wrapper: forces callers to handle either a loaded field or a clear error message.
 */
sealed interface GeoJsonParseResult {
    data class Success(val field: FieldBoundary, val rawFeature: GeoJsonFeatureDto) : GeoJsonParseResult
    data class Error(val reason: String) : GeoJsonParseResult
}

/**
 * Parses and validates GeoJSON text files into clean app objects, and converts app objects
 * back into GeoJSON strings so MapLibre can draw them onto the screen.
 */
object GeoJsonParser {

    /** Reads raw GeoJSON text (Feature or FeatureCollection) into a validated [FieldBoundary]. */
    fun parseFieldBoundary(rawJson: String, assetFileName: String = ""): GeoJsonParseResult {
        val root = try {
            SimpleJsonParser.parse(rawJson)
        } catch (ex: Exception) {
            return GeoJsonParseResult.Error("Malformed JSON: ${ex.message ?: "parse error"}")
        }

        val rootObj = root as? JsonValue.Obj
            ?: return GeoJsonParseResult.Error("GeoJSON root must be a JSON object")

        val rootType = (rootObj.entries["type"] as? JsonValue.Str)?.value
            ?: return GeoJsonParseResult.Error("Missing GeoJSON 'type' field")

        val featureObj: JsonValue.Obj = when (rootType) {
            "FeatureCollection" -> {
                val features = (rootObj.entries["features"] as? JsonValue.Arr)?.items
                    ?: return GeoJsonParseResult.Error("FeatureCollection missing 'features' array")
                val first = features.firstOrNull() as? JsonValue.Obj
                    ?: return GeoJsonParseResult.Error("FeatureCollection contains no valid Feature")
                first
            }
            "Feature" -> rootObj
            else -> return GeoJsonParseResult.Error("Unsupported root GeoJSON type '$rootType'")
        }

        val featureDto = parseFeatureDto(featureObj)
            ?: return GeoJsonParseResult.Error("Feature missing valid Polygon geometry")

        val polygonDto = featureDto.polygon
            ?: return GeoJsonParseResult.Error("Only Polygon field boundaries are supported")

        val outerRingPairs = polygonDto.rings.firstOrNull()
            ?: return GeoJsonParseResult.Error("Polygon has no outer coordinate ring")

        if (outerRingPairs.size < 4) {
            return GeoJsonParseResult.Error("Polygon ring must contain at least 4 coordinates")
        }

        val geoPoints = outerRingPairs.map { (lon, lat) ->
            if (!lon.isFinite() || !lat.isFinite() || lon !in -180.0..180.0 || lat !in -90.0..90.0) {
                return GeoJsonParseResult.Error("Coordinate out of WGS84 range: [$lon, $lat]")
            }
            GeoPoint(latitude = lat, longitude = lon)
        }

        val firstPt = geoPoints.first()
        val lastPt = geoPoints.last()
        val closedRing = if (firstPt == lastPt) geoPoints else geoPoints + firstPt

        val props = featureDto.properties
        val fieldId = props["field_id"] ?: featureDto.id ?: "field-${assetFileName.ifBlank { "local" }}"
        val fieldName = props["name"] ?: "Unnamed Field"
        val region = props["region"] ?: "Local Plot"
        val crop = props["crop"] ?: "Mixed Crop"
        val areaHa = props["area_ha"]?.toDoubleOrNull()
            ?: CoordinateConverter.computePolygonAreaHectares(closedRing)

        val domainField = FieldBoundary(
            id = fieldId,
            name = fieldName,
            region = region,
            cropType = crop,
            areaHectares = areaHa,
            outerRing = closedRing,
            properties = props,
            assetFileName = assetFileName
        )
        return GeoJsonParseResult.Success(field = domainField, rawFeature = featureDto)
    }

    /** Reads a JSON Feature object and extracts its id, properties map, and Polygon coordinate rings. */
    private fun parseFeatureDto(featureObj: JsonValue.Obj): GeoJsonFeatureDto? {
        val type = (featureObj.entries["type"] as? JsonValue.Str)?.value ?: return null
        if (type != "Feature") return null

        val id = when (val rawId = featureObj.entries["id"]) {
            is JsonValue.Str -> rawId.value
            is JsonValue.Num -> rawId.value.toString()
            else -> null
        }

        val propsObj = featureObj.entries["properties"] as? JsonValue.Obj
        val props = linkedMapOf<String, String>()
        propsObj?.entries?.forEach { (k, v) ->
            when (v) {
                is JsonValue.Str -> props[k] = v.value
                is JsonValue.Num -> props[k] = v.value.toString()
                is JsonValue.Bool -> props[k] = v.value.toString()
                else -> Unit
            }
        }

        val geomObj = featureObj.entries["geometry"] as? JsonValue.Obj ?: return null
        val geomType = (geomObj.entries["type"] as? JsonValue.Str)?.value ?: return null
        if (geomType != "Polygon") {
            return GeoJsonFeatureDto(id, props, geomType, null)
        }

        val coordsArr = geomObj.entries["coordinates"] as? JsonValue.Arr ?: return null
        val rings = mutableListOf<List<Pair<Double, Double>>>()
        for (ringItem in coordsArr.items) {
            val ringArr = ringItem as? JsonValue.Arr ?: return null
            val ringPoints = mutableListOf<Pair<Double, Double>>()
            for (ptItem in ringArr.items) {
                val ptArr = ptItem as? JsonValue.Arr ?: return null
                if (ptArr.items.size < 2) return null
                val lon = (ptArr.items[0] as? JsonValue.Num)?.value ?: return null
                val lat = (ptArr.items[1] as? JsonValue.Num)?.value ?: return null
                ringPoints.add(lon to lat)
            }
            rings.add(ringPoints)
        }

        return GeoJsonFeatureDto(
            id = id,
            properties = props,
            geometryType = geomType,
            polygon = GeoJsonPolygonDto(rings)
        )
    }

    /** Parses a saved GeoJSON LineString back into Kotlin GeoPoints (used when loading tracks from Room SQLite). */
    fun parseLineStringPoints(rawJson: String): List<GeoPoint> {
        val root = runCatching { SimpleJsonParser.parse(rawJson) }.getOrNull() as? JsonValue.Obj
            ?: return emptyList()
        val geom = when ((root.entries["type"] as? JsonValue.Str)?.value) {
            "Feature" -> root.entries["geometry"] as? JsonValue.Obj
            "LineString" -> root
            else -> null
        } ?: return emptyList()
        if ((geom.entries["type"] as? JsonValue.Str)?.value != "LineString") return emptyList()
        val coords = geom.entries["coordinates"] as? JsonValue.Arr ?: return emptyList()
        return coords.items.mapNotNull { item ->
            val pair = item as? JsonValue.Arr ?: return@mapNotNull null
            if (pair.items.size < 2) return@mapNotNull null
            val lon = (pair.items[0] as? JsonValue.Num)?.value ?: return@mapNotNull null
            val lat = (pair.items[1] as? JsonValue.Num)?.value ?: return@mapNotNull null
            GeoPoint(latitude = lat, longitude = lon)
        }
    }

    // --- Serialization helpers: convert clean Kotlin Domain Models back to GeoJSON for MapLibre & Room ---

    /** Converts one active field polygon into a GeoJSON FeatureCollection string for MapLibre to draw. */
    fun fieldToGeoJsonFeatureCollection(field: FieldBoundary): String =
        fieldsToGeoJsonFeatureCollection(listOf(field))

    /**
     * Converts multiple neighboring farm fields into a single GeoJSON FeatureCollection.
     * Why: lets MapLibre draw all nearby blocks across a big multi-plot farm in one GPU call.
     */
    fun fieldsToGeoJsonFeatureCollection(fields: List<FieldBoundary>): String {
        if (fields.isEmpty()) return EMPTY_FEATURE_COLLECTION
        val features = fields.joinToString(",") { field ->
            val ringJson = formatCoordList(field.outerRing)
            """
            {
              "type": "Feature",
              "properties": {"id": "${escapeJson(field.id)}", "name": "${escapeJson(field.name)}"},
              "geometry": {
                "type": "Polygon",
                "coordinates": [[$ringJson]]
              }
            }
            """.trimIndent()
        }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }

    /** Serializes the AB reference line and all parallel work swaths into a GeoJSON FeatureCollection. */
    fun guidanceToGeoJsonFeatureCollection(plan: GuidancePlan?, activeSwathIndex: Int?): String {
        if (plan == null || plan.lines.isEmpty()) return EMPTY_FEATURE_COLLECTION
        val features = plan.lines.joinToString(",") { line ->
            val kind = when {
                line.isPrimaryAb -> "ab"
                activeSwathIndex != null && line.swathIndex == activeSwathIndex -> "active"
                else -> "parallel"
            }
            """
            {
              "type": "Feature",
              "properties": {"kind": "$kind", "swath": ${line.swathIndex}},
              "geometry": {
                "type": "LineString",
                "coordinates": [${formatCoord(line.start)}, ${formatCoord(line.end)}]
              }
            }
            """.trimIndent()
        }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }

    /** Converts a GPS bread-crumb trail into a GeoJSON FeatureCollection for MapLibre LineLayers. */
    fun lineStringToFeatureCollection(points: List<GeoPoint>, kind: String = "track"): String {
        if (points.size < 2) return EMPTY_FEATURE_COLLECTION
        val coords = formatCoordList(points)
        return """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "properties": {"kind": "$kind"},
                  "geometry": {
                    "type": "LineString",
                    "coordinates": [$coords]
                  }
                }
              ]
            }
        """.trimIndent()
    }

    /** Converts a recorded drive into a standalone GeoJSON Feature string for SQLite storage & cloud sync. */
    fun lineStringToGeoJsonString(points: List<GeoPoint>, name: String): String {
        val coords = formatCoordList(points)
        return """
            {
              "type": "Feature",
              "properties": {"name": "${escapeJson(name)}"},
              "geometry": {
                "type": "LineString",
                "coordinates": [$coords]
              }
            }
        """.trimIndent()
    }

    /** Converts labeled markers (like Point A, Point B, or Tractor position) into GeoJSON Point features. */
    fun pointsToFeatureCollection(labeledPoints: List<Pair<GeoPoint, String>>): String {
        if (labeledPoints.isEmpty()) return EMPTY_FEATURE_COLLECTION
        val features = labeledPoints.joinToString(",") { (pt, label) ->
            """
            {
              "type": "Feature",
              "properties": {"label": "${escapeJson(label)}"},
              "geometry": {
                "type": "Point",
                "coordinates": ${formatCoord(pt)}
              }
            }
            """.trimIndent()
        }
        return """{"type":"FeatureCollection","features":[$features]}"""
    }

    private fun formatCoordList(points: List<GeoPoint>): String =
        points.joinToString(",") { formatCoord(it) }

    // GeoJSON specification requires [longitude, latitude] order and US dot decimals (e.g. 77.599).
    private fun formatCoord(point: GeoPoint): String =
        String.format(Locale.US, "[%.7f,%.7f]", point.longitude, point.latitude)

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    const val EMPTY_FEATURE_COLLECTION = """{"type":"FeatureCollection","features":[]}"""
}
