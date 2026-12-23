package com.puzzlebench.healthtracker.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ErrorMessagesTest {

    @Test
    fun everyErrorReasonHasANonEmptyMessage() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        for (reason in ErrorReason.entries) {
            assertTrue("$reason has no message", context.getString(reason.messageRes()).isNotBlank())
        }
    }
}
