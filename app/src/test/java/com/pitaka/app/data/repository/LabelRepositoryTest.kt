package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LabelRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var labelRepository: LabelRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        labelRepository = LabelRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun resolveOrCreateLabelIds_neverProducesNegativeToneIndexEvenForIntMinValueHashCode() = runTest {
        // "polygenelubricants" has String.hashCode() == Int.MIN_VALUE (-2147483648)
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())

        val names = listOf(
            "work",
            "polygenelubricants",
            "GydZG_",
            "DESIGNING WORKHOUSES".replace(" ", ""),
            "reimburse",
            "baon",
        )
        val ids = labelRepository.resolveOrCreateLabelIds(names)
        assertEquals(names.size, ids.size)

        val stored = labelRepository.observeLabelsWithCount().first().map { it.label }
        assertEquals(names.size, stored.size)
        for (label in stored) {
            assertTrue(
                "Expected toneIndex in 0..7 for '${label.name}', got ${label.toneIndex}",
                label.toneIndex in 0..7,
            )
        }
    }
}
