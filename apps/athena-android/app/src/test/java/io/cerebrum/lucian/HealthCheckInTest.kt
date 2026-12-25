package io.cerebrum.lucian

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthCheckInTest {
    @Test fun convertsLegacyNegativeRatingsWithoutChangingNewRatings() {
        assertEquals(5, positiveRating("starting", 1, ""))
        assertEquals(1, positiveRating("distractibility", 5, ""))
        assertEquals(0, positiveRating("overwhelm", 0, ""))
        assertEquals(2, positiveRating("starting", 2, "positive-v1"))
        assertEquals(4, positiveRating("focus", 4, ""))
    }

    @Test fun separatesTwiceDailyMedication() {
        assertEquals(listOf("morning", "evening"), medicationSlots("medicine", "One tablet twice a day").map { it.first })
        assertEquals(listOf("daily"), medicationSlots("medicine", "One tablet each day").map { it.first })
        assertEquals(listOf("taken"), medicationSlots("supplement", "One serving").map { it.first })
    }
}
