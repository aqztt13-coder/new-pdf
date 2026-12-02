package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.pdf.parsePageRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read Arabic app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("أدوات PDF", appName)
    }

    @Test
    fun `parsePageRange handles ranges, Arabic digits, and invalid input`() {
        assertEquals(listOf(1, 2, 3, 5), parsePageRange("1-3, 5", 10))
        assertEquals(listOf(2, 3, 4, 7), parsePageRange("٢-٤، ٧", 10))
        assertNull(parsePageRange("1-15", 10))
        assertNull(parsePageRange("5-2", 10))
        assertNull(parsePageRange("", 10))
    }
}
