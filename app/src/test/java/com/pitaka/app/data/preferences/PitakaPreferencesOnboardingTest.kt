package com.pitaka.app.data.preferences

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PitakaPreferencesOnboardingTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun freshInstall_startsWithOnboardingIncompleteAndPersistsAcrossRelaunch() {
        val firstLaunch = PitakaPreferences(context)
        assertFalse(firstLaunch.onboardingCompleted.value)

        // Simulating app kill before finishing onboarding must still require onboarding.
        val secondLaunch = PitakaPreferences(context)
        assertFalse(secondLaunch.onboardingCompleted.value)

        secondLaunch.markOnboardingCompleted()
        assertTrue(secondLaunch.onboardingCompleted.value)

        val thirdLaunch = PitakaPreferences(context)
        assertTrue(thirdLaunch.onboardingCompleted.value)
    }

    @Test
    fun upgradedExistingInstall_withFirstLaunchMillis_autoSkipsOnboarding() {
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("first_launch_millis", 1_700_000_000_000L)
            .commit()

        val upgraded = PitakaPreferences(context)
        assertTrue(upgraded.onboardingCompleted.value)
    }

    @Test
    fun upgradedExistingInstall_withStarterSeedFlag_autoSkipsOnboarding() {
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("starter_data_seeded", true)
            .commit()

        val upgraded = PitakaPreferences(context)
        assertTrue(upgraded.onboardingCompleted.value)
    }
}
