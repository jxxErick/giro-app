package br.dev.erick.giro.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

class BikeDetailViewModelTest {

    @Test
    fun `correction is what the dashboard shows minus the estimate without it`() {
        // Registered at 12 000 km, 28 km recorded, dashboard says 12 500
        assertEquals(472.0, BikeDetailViewModel.adjustmentFor(12_500.0, 12_000.0, 28.0), 1e-9)
        // Dashboard below the estimate: negative correction
        assertEquals(-8.0, BikeDetailViewModel.adjustmentFor(12_020.0, 12_000.0, 28.0), 1e-9)
    }
}
