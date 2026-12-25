package io.github.halilozel1903.automedia.sample

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The few icons the sample needs, drawn on a 24 x 24 grid (no icon library). */
object SampleIcons {

    private fun icon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .path(fill = SolidColor(Color.Black), pathBuilder = block)
            .build()

    val Play: ImageVector = icon("Play") {
        moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close()
    }

    val Pause: ImageVector = icon("Pause") {
        moveTo(6f, 5f); lineTo(10f, 5f); lineTo(10f, 19f); lineTo(6f, 19f); close()
        moveTo(14f, 5f); lineTo(18f, 5f); lineTo(18f, 19f); lineTo(14f, 19f); close()
    }

    val Next: ImageVector = icon("Next") {
        moveTo(6f, 6f); lineTo(14.5f, 12f); lineTo(6f, 18f); close()
        moveTo(16f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(16f, 18f); close()
    }

    val Previous: ImageVector = icon("Previous") {
        moveTo(18f, 6f); lineTo(9.5f, 12f); lineTo(18f, 18f); close()
        moveTo(6f, 6f); lineTo(8f, 6f); lineTo(8f, 18f); lineTo(6f, 18f); close()
    }

    val Back: ImageVector = icon("Back") {
        moveTo(20f, 11f); lineTo(7.8f, 11f); lineTo(13.4f, 5.4f); lineTo(12f, 4f); lineTo(4f, 12f)
        lineTo(12f, 20f); lineTo(13.4f, 18.6f); lineTo(7.8f, 13f); lineTo(20f, 13f); close()
    }

    val Search: ImageVector = icon("Search") {
        // A ring and a handle.
        moveTo(10f, 3f)
        arcTo(7f, 7f, 0f, true, true, 9.99f, 3f)
        close()
        moveTo(10f, 5f)
        arcTo(5f, 5f, 0f, true, false, 10.01f, 5f)
        close()
        moveTo(14.6f, 16f); lineTo(16f, 14.6f); lineTo(21f, 19.6f); lineTo(19.6f, 21f); close()
    }

    val Check: ImageVector = icon("Check") {
        moveTo(9f, 16.2f); lineTo(4.8f, 12f); lineTo(3.4f, 13.4f); lineTo(9f, 19f); lineTo(21f, 7f); lineTo(19.6f, 5.6f); close()
    }

    val Download: ImageVector = icon("Download") {
        moveTo(11f, 4f); lineTo(13f, 4f); lineTo(13f, 12f); lineTo(16f, 12f); lineTo(12f, 16.5f); lineTo(8f, 12f); lineTo(11f, 12f); close()
        moveTo(5f, 18f); lineTo(19f, 18f); lineTo(19f, 20f); lineTo(5f, 20f); close()
    }

    val Chevron: ImageVector = icon("Chevron") {
        moveTo(9f, 6f); lineTo(10.4f, 4.6f); lineTo(17.8f, 12f); lineTo(10.4f, 19.4f); lineTo(9f, 18f); lineTo(15f, 12f); close()
    }

    val Close: ImageVector = icon("Close") {
        moveTo(6.4f, 5f); lineTo(12f, 10.6f); lineTo(17.6f, 5f); lineTo(19f, 6.4f); lineTo(13.4f, 12f); lineTo(19f, 17.6f)
        lineTo(17.6f, 19f); lineTo(12f, 13.4f); lineTo(6.4f, 19f); lineTo(5f, 17.6f); lineTo(10.6f, 12f); lineTo(5f, 6.4f); close()
    }
}
