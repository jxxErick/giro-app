package br.dev.erick.giro.service

import br.dev.erick.giro.model.Ride
import br.dev.erick.giro.model.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ExportServiceTest {

    private val start = 1_797_202_978_000L // 2026-12-13T23:02:58Z
    private val ride = Ride(id = 7, bikeId = 1, startedAt = start, title = "Rolê <Serra> & volta")

    private fun sample(segment: Int, second: Int, altitude: Double? = 1050.5, speed: Double? = 10.0) = Sample(
        rideId = 7,
        segment = segment,
        elapsedNanos = second * 1_000_000_000L,
        epochMs = start + second * 1000L,
        lat = -15.7942018,
        lon = -47.8822145,
        altitudeM = altitude,
        speedMps = speed,
        bearing = null,
        horizontalAccM = 4.0,
        speedAccMps = 0.5,
        satellites = 12,
    )

    @Test
    fun `file name is ascii, dated and slugged`() {
        assertEquals("giro-2026-12-13-role-serra-volta", ExportService.fileName(ride))
    }

    @Test
    fun `gpx splits pauses into segments and escapes the title`() {
        val gpx = ExportService.gpx(ride, listOf(sample(0, 0), sample(0, 1), sample(1, 60, altitude = null)))

        assertEquals(2, Regex("<trkseg>").findAll(gpx).count())
        assertEquals(3, Regex("<trkpt ").findAll(gpx).count())
        assertTrue(gpx.contains("<name>Rolê &lt;Serra&gt; &amp; volta</name>"))
        assertTrue(gpx.contains("""<trkpt lat="-15.7942018" lon="-47.8822145"><ele>1050.5</ele><time>2026-12-13T23:02:58Z</time></trkpt>"""))
        // A fix without altitude has no ele at all
        assertTrue(gpx.contains("""<trkpt lat="-15.7942018" lon="-47.8822145"><time>2026-12-13T23:03:58Z</time></trkpt>"""))
    }

    @Test
    fun `csv uses dots and km per hour whatever the phone language`() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
        try {
            val lines = ExportService.csv(listOf(sample(0, 0), sample(0, 1, speed = null))).trim().lines()

            assertEquals(3, lines.size)
            assertEquals("time_utc,segment,lat,lon,altitude_m,speed_kmh,horizontal_acc_m,speed_acc_kmh,satellites", lines[0])
            assertEquals("2026-12-13T23:02:58Z,0,-15.7942018,-47.8822145,1050.5,36.00,4.0,1.80,12", lines[1])
            assertEquals("", lines[2].split(",")[5])
            assertFalse(lines[1].contains(";"))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
