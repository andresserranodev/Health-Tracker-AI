package com.puzzlebench.healthtracker.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.download.DownloadFailure
import com.puzzlebench.healthtracker.download.ModelState
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModelCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var downloads = 0
    private var cancels = 0
    private var deletes = 0

    private fun str(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun show(state: ModelState) = rule.setContent {
        HealthTrackerTheme {
            ModelCard(state, onDownload = { downloads++ }, onCancel = { cancels++ }, onDelete = { deletes++ })
        }
    }

    @Test
    fun notDownloaded_describesTheModelAndOffersDownload() {
        show(ModelState.NotDownloaded)

        rule.onNodeWithText(str(R.string.model_description)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.model_download)).performClick()

        assertEquals(1, downloads)
    }

    @Test
    fun downloading_showsPercentAndCancels() {
        show(ModelState.Downloading(bytes = 250, total = 1000))

        rule.onNodeWithText(str(R.string.model_progress, 25)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.model_cancel)).performClick()

        assertEquals(1, cancels)
    }

    @Test
    fun downloading_withUnknownTotalShowsZeroPercent() {
        show(ModelState.Downloading(bytes = 250, total = 0))

        rule.onNodeWithText(str(R.string.model_progress, 0)).assertIsDisplayed()
    }

    @Test
    fun ready_offersDelete() {
        show(ModelState.Ready)

        rule.onNodeWithText(str(R.string.model_ready)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.model_delete)).performClick()

        assertEquals(1, deletes)
    }

    @Test
    fun failedOnNetwork_explainsAndOffersRetry() {
        show(ModelState.Failed(DownloadFailure.Network))

        rule.onNodeWithText(str(R.string.model_failed_network)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.model_download)).performClick()

        assertEquals(1, downloads)
    }

    @Test
    fun failedOnStorage_saysThereIsNotEnoughSpace() {
        show(ModelState.Failed(DownloadFailure.Storage))

        rule.onNodeWithText(str(R.string.model_failed_storage)).assertIsDisplayed()
    }
}
