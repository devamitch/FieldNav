// Package declaration: keeps ISOBUS-GEO (tractor hardware standard) code separated cleanly.
package com.example.fieldnav.isobus

// Import our domain models so XML tractor files convert directly into app-ready objects.
import com.example.fieldnav.domain.models.FieldBoundary
import com.example.fieldnav.domain.models.GeoPoint
import com.example.fieldnav.domain.models.GuidancePlan
import com.example.fieldnav.domain.models.ImplementConfig
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.geo.CoordinateConverter
// Standard Java/Android XML DOM parser + Locale for decimal formatting (always '.' never ',').
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToLong

/**
 * Result returned when importing an ISO 11783-10 (ISOBUS-GEO) TASKDATA.XML file.
 */
sealed interface IsobusParseResult {
    data class Success(
        val field: FieldBoundary,
        val pointA: GeoPoint?,
        val pointB: GeoPoint?,
        val swathWidthMeters: Double?
    ) : IsobusParseResult

    data class Error(val reason: String) : IsobusParseResult
}

/**
 * ISOBUS-GEO (ISO 11783-10 TaskXML) Integration Engine.
 *
 * Why this exists (even for non-farmers / non-Android developers):
 * Real tractor terminals (John Deere, TAFE, FieldBee, Fendt) exchange farm maps using an
 * international tractor XML format called ISOXML (usually saved as `TASKDATA.XML`).
 * - `<PFD>` = Partfield (the farm plot name & area in square metres).
 * - `<PLN>` / `<LSG>` / `<PNT>` = Polygon boundary ring using GPS latitude (C) and longitude (D).
 * - `<GPN>` = GuidancePattern (the straight A-B guidance line + implement width in millimetres).
 */
object IsobusTaskXmlCodec {

    /**
     * Exports our active [field], optional [guidancePlan], [implement], and [tracks]
     * into a standards-aligned ISO 11783-10 `TASKDATA.XML` document.
     */
    fun exportTaskDataXml(
        field: FieldBoundary,
        guidancePlan: GuidancePlan?,
        implement: ImplementConfig,
        tracks: List<RecordedTrack> = emptyList()
    ): String {
        val areaSqMeters = (field.areaHectares * 10_000.0).roundToLong()
        val swathWidthMm = (implement.effectiveSpacingMeters * 1000.0).roundToLong()
        val partfieldId = field.properties["isobus_partfield_id"] ?: "PFD-1"

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<ISO11783_TaskData VersionMajor="4" VersionMinor="0" ManagementSoftwareManufacturer="FieldNav Mini" ManagementSoftwareVersion="1.0" DataTransferOrigin="1">""")
        sb.appendLine("""  <PFD A="$partfieldId" B="${escapeXml(field.id)}" C="${escapeXml(field.name)}" D="$areaSqMeters">""")

        // Outer boundary polygon (PLN Type 1 = Exterior boundary, LSG Type 1 = Outer ring)
        sb.appendLine("""    <PLN A="1" B="${escapeXml(field.cropType)}">""")
        sb.appendLine("""      <LSG A="1">""")
        field.outerRing.forEachIndexed { idx, pt ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    """        <PNT A="2" B="P%d" C="%.7f" D="%.7f"/>""",
                    idx + 1,
                    pt.latitude,
                    pt.longitude
                )
            )
        }
        sb.appendLine("""      </LSG>""")
        sb.appendLine("""    </PLN>""")

        // GuidancePattern (GPN B="1" => AB Straight Line, F = swath width in mm)
        if (guidancePlan != null) {
            sb.appendLine("""    <GPN A="GPN-1" B="1" C="AB Straight" D="1" E="1" F="$swathWidthMm">""")
            sb.appendLine("""      <LSG A="5">""")
            sb.appendLine(
                String.format(
                    Locale.US,
                    """        <PNT A="6" B="PointA" C="%.7f" D="%.7f"/>""",
                    guidancePlan.pointA.latitude,
                    guidancePlan.pointA.longitude
                )
            )
            sb.appendLine(
                String.format(
                    Locale.US,
                    """        <PNT A="7" B="PointB" C="%.7f" D="%.7f"/>""",
                    guidancePlan.pointB.latitude,
                    guidancePlan.pointB.longitude
                )
            )
            sb.appendLine("""      </LSG>""")
            sb.appendLine("""    </GPN>""")
        }

        sb.appendLine("""  </PFD>""")

        // Optional Task element linking Partfield + TimeLog metadata for saved tractor drives
        if (tracks.isNotEmpty()) {
            sb.appendLine("""  <TSK A="TSK-1" B="${escapeXml(field.name)} Mission" E="$partfieldId" G="4">""")
            tracks.forEachIndexed { idx, track ->
                sb.appendLine("""    <TLG A="TLG-${idx + 1}" B="${escapeXml(track.name)}" C="1"/>""")
            }
            sb.appendLine("""  </TSK>""")
        }

        sb.appendLine("""</ISO11783_TaskData>""")
        return sb.toString()
    }

    /**
     * Parses an ISO 11783-10 `TASKDATA.XML` document back into our [FieldBoundary] + AB line.
     */
    fun parseTaskDataXml(xmlText: String): IsobusParseResult {
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                // Disable external DTD loading to stay safe against XXE XML attacks.
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            }
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(ByteArrayInputStream(xmlText.toByteArray(Charsets.UTF_8)))
            val pfdList = doc.getElementsByTagName("PFD")
            if (pfdList.length == 0) {
                return IsobusParseResult.Error("No <PFD> Partfield element found in ISOXML.")
            }

            val pfd = pfdList.item(0) as Element
            val partfieldId = pfd.getAttribute("A").ifBlank { "PFD-IMPORT" }
            val fieldId = pfd.getAttribute("B").ifBlank { partfieldId }
            val fieldName = pfd.getAttribute("C").ifBlank { "Imported ISOBUS Field" }
            val areaM2 = pfd.getAttribute("D").toDoubleOrNull()

            // Extract boundary points from the first <PLN>/<LSG>/<PNT>
            val plnList = pfd.getElementsByTagName("PLN")
            if (plnList.length == 0) {
                return IsobusParseResult.Error("<PFD> has no <PLN> polygon boundary.")
            }
            val pln = plnList.item(0) as Element
            val crop = pln.getAttribute("B").ifBlank { "ISOBUS Crop" }
            val ringPoints = mutableListOf<GeoPoint>()
            val pntNodes = pln.getElementsByTagName("PNT")
            for (i in 0 until pntNodes.length) {
                val pnt = pntNodes.item(i) as Element
                val lat = pnt.getAttribute("C").toDoubleOrNull() ?: continue
                val lon = pnt.getAttribute("D").toDoubleOrNull() ?: continue
                if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                    ringPoints.add(GeoPoint(latitude = lat, longitude = lon))
                }
            }
            if (ringPoints.size < 3) {
                return IsobusParseResult.Error("ISOBUS boundary needs at least 3 valid <PNT> corners.")
            }
            val closedRing = if (ringPoints.first() == ringPoints.last()) ringPoints else ringPoints + ringPoints.first()
            val areaHa = areaM2?.let { it / 10_000.0 } ?: CoordinateConverter.computePolygonAreaHectares(closedRing)

            // Optional GuidancePattern <GPN>
            var ptA: GeoPoint? = null
            var ptB: GeoPoint? = null
            var swathWidthMeters: Double? = null
            val gpnList = pfd.getElementsByTagName("GPN")
            if (gpnList.length > 0) {
                val gpn = gpnList.item(0) as Element
                val widthMm = gpn.getAttribute("F").toDoubleOrNull()
                if (widthMm != null && widthMm > 100.0) {
                    swathWidthMeters = widthMm / 1000.0
                }
                val gpnPts = gpn.getElementsByTagName("PNT")
                for (i in 0 until gpnPts.length) {
                    val pt = gpnPts.item(i) as Element
                    val lat = pt.getAttribute("C").toDoubleOrNull() ?: continue
                    val lon = pt.getAttribute("D").toDoubleOrNull() ?: continue
                    when (pt.getAttribute("A")) {
                        "6" -> ptA = GeoPoint(lat, lon)
                        "7" -> ptB = GeoPoint(lat, lon)
                    }
                }
            }

            IsobusParseResult.Success(
                field = FieldBoundary(
                    id = fieldId,
                    name = fieldName,
                    region = "ISOBUS-GEO Import",
                    cropType = crop,
                    areaHectares = areaHa,
                    outerRing = closedRing,
                    properties = mapOf(
                        "isobus_partfield_id" to partfieldId,
                        "standard" to "ISO-11783-10"
                    ),
                    assetFileName = "TASKDATA.XML"
                ),
                pointA = ptA,
                pointB = ptB,
                swathWidthMeters = swathWidthMeters
            )
        } catch (ex: Exception) {
            IsobusParseResult.Error("Invalid ISOXML: ${ex.message ?: "parse error"}")
        }
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
