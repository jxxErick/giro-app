package br.dev.erick.giro.ui.chart

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurveChartTest {

    private val curve = CurveSeries("a", doubleArrayOf(0.0, 1.0, 3.0), doubleArrayOf(0.0, 20.0, 60.0), Color.Black)

    @Test
    fun `interpolates between points and stays null outside the curve`() {
        assertEquals(0.0, valueAt(curve, 0.0)!!, 1e-9)
        assertEquals(10.0, valueAt(curve, 0.5)!!, 1e-9)
        assertEquals(40.0, valueAt(curve, 2.0)!!, 1e-9)
        assertEquals(60.0, valueAt(curve, 3.0)!!, 1e-9)
        assertNull(valueAt(curve, 3.1))
        assertNull(valueAt(curve, -0.1))
    }
}
