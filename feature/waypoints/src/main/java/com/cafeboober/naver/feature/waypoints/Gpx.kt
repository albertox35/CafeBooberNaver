package com.cafeboober.naver.feature.waypoints

import android.util.Xml
import com.cafeboober.naver.core.capability.LatLon
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class GpxData(val waypoints: List<Waypoint>, val track: List<Pair<LatLon, Double?>>, val name: String?)

/** GPX 1.1 import/export (streaming: no carga el XML entero en memoria). */
object Gpx {

    fun write(out: Writer, name: String, waypoints: List<Waypoint>, track: List<Pair<LatLon, Double?>>) {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        out.write("""<?xml version="1.0" encoding="UTF-8"?>""" + "\n")
        out.write("""<gpx version="1.1" creator="CafeBooberNaver" xmlns="http://www.topografix.com/GPX/1/1">""" + "\n")
        out.write("<metadata><name>${esc(name)}</name><time>${iso.format(Date())}</time></metadata>\n")
        waypoints.forEach { w -> out.write("""<wpt lat="${w.pos.lat}" lon="${w.pos.lon}"><name>${esc(w.name)}</name></wpt>""" + "\n") }
        if (track.isNotEmpty()) {
            out.write("<trk><name>${esc(name)}</name><trkseg>\n")
            track.forEach { (p, ele) ->
                out.write("""<trkpt lat="${p.lat}" lon="${p.lon}">""")
                if (ele != null) out.write("<ele>${"%.1f".format(Locale.US, ele)}</ele>")
                out.write("</trkpt>\n")
            }
            out.write("</trkseg></trk>\n")
        }
        out.write("</gpx>\n")
        out.flush()
    }

    fun read(input: InputStream): GpxData {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(input, null)
        val wpts = ArrayList<Waypoint>(); val trk = ArrayList<Pair<LatLon, Double?>>()
        var gpxName: String? = null
        var cur: LatLon? = null; var curName: String? = null; var curEle: Double? = null; var inWpt = false
        var text = ""
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "wpt", "trkpt", "rtept" -> {
                        cur = LatLon(p.getAttributeValue(null, "lat").toDouble(), p.getAttributeValue(null, "lon").toDouble())
                        inWpt = p.name == "wpt"; curName = null; curEle = null
                    }
                }
                XmlPullParser.TEXT -> text = p.text
                XmlPullParser.END_TAG -> when (p.name) {
                    "name" -> if (cur != null) curName = text.trim() else if (gpxName == null) gpxName = text.trim()
                    "ele" -> curEle = text.trim().toDoubleOrNull()
                    "wpt" -> { cur?.let { wpts += Waypoint(curName ?: "Punto ${wpts.size + 1}", it) }; cur = null }
                    "trkpt", "rtept" -> { cur?.let { trk += it to curEle }; cur = null }
                }
            }
        }
        return GpxData(wpts, trk, gpxName)
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
