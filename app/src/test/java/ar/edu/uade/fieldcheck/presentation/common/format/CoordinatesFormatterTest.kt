package ar.edu.uade.fieldcheck.presentation.common.format

import org.junit.Assert.assertEquals
import org.junit.Test

class CoordinatesFormatterTest {

    @Test
    fun `coordinates use five decimals and a dot whatever the phone language is`() {
        assertEquals("-34.60372, -58.38159", CoordinatesFormatter.format(-34.603722, -58.381592))
    }

    @Test
    fun `whole numbers keep their decimals`() {
        assertEquals("0.00000, 10.00000", CoordinatesFormatter.format(0.0, 10.0))
    }
}
