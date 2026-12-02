package com.example.weather

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupSmokeTest {
    @Test
    fun applicationAndMainActivityStartOnAndroid10() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(
            "Manifest must load QandilApplication so early crash diagnostics are active",
            context.applicationContext is QandilApplication
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse("MainActivity finished during startup", activity.isFinishing)
                assertFalse("MainActivity was destroyed during startup", activity.isDestroyed)
            }
        }
    }
}
