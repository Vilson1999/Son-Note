package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun readStringResourcesFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Son Note", context.getString(R.string.app_name))
        assertEquals("Note", context.getString(R.string.launcher_label))
        assertEquals("Vilson Sonkar", context.getString(R.string.developer_name))
    }
}
