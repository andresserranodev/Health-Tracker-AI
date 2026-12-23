package com.puzzlebench.healthtracker.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme

/** Light and dark theme. */
@Preview(name = "Light", group = "Theme", showBackground = true)
@Preview(
    name = "Dark",
    group = "Theme",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
annotation class LightDarkPreviews

/** The system font size setting, from smallest to the largest accessibility size. */
@Preview(name = "Font 85%", group = "Font size", fontScale = 0.85f, showBackground = true)
@Preview(name = "Font 100%", group = "Font size", fontScale = 1.0f, showBackground = true)
@Preview(name = "Font 130%", group = "Font size", fontScale = 1.3f, showBackground = true)
@Preview(name = "Font 200%", group = "Font size", fontScale = 2.0f, showBackground = true)
annotation class FontScalePreviews

/** Screen densities (mdpi, xhdpi, xxxhdpi) on a 360 dp wide phone, plus a narrow 320 dp one. */
@Preview(name = "mdpi", group = "Density", device = "spec:width=360dp,height=640dp,dpi=160", showBackground = true)
@Preview(name = "xhdpi", group = "Density", device = "spec:width=360dp,height=640dp,dpi=320", showBackground = true)
@Preview(name = "xxxhdpi", group = "Density", device = "spec:width=360dp,height=640dp,dpi=640", showBackground = true)
@Preview(name = "Narrow 320dp", group = "Density", device = "spec:width=320dp,height=640dp,dpi=320", showBackground = true)
annotation class DensityPreviews

/** Every theme, font size and density: use on the main states of a component. */
@LightDarkPreviews
@FontScalePreviews
@DensityPreviews
annotation class AllConfigurationPreviews

/** Theme and padding shared by component previews. */
@Composable
fun PreviewSurface(content: @Composable () -> Unit) {
    HealthTrackerTheme {
        Surface(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.padding(16.dp)) { content() }
        }
    }
}
