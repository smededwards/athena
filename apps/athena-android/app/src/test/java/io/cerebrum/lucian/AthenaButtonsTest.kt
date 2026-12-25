package io.cerebrum.lucian

import org.junit.Assert.assertEquals
import org.junit.Test

class AthenaButtonsTest {
    @Test fun keepsAcronymsAndTitleCasesActions() {
        assertEquals("Check Daily Device Data", buttonTitle("Check daily device data"))
        assertEquals("Today's ADHD Check-In", buttonTitle("Today's ADHD check-in"))
        assertEquals("Pull from GitHub", buttonTitle("Pull from GitHub"))
    }
}
