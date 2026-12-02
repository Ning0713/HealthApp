package com.ningfive.healthapp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight Material-style 24dp vector icons replacing the 55MB material-icons-extended library.
 */
object AppIcons {

    private fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun fillPath(builder: ImageVector.Builder, draw: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        builder.path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.NonZero,
            pathBuilder = draw
        )
    }

    private fun strokePath(
        builder: ImageVector.Builder,
        width: Float = 2f,
        draw: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        builder.path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = draw
        )
    }

    val Restaurant: ImageVector by lazy {
        icon("Restaurant") {
            strokePath(this) {
                // Fork
                moveTo(6f, 3f); lineTo(6f, 10f)
                moveTo(9f, 3f); lineTo(9f, 10f)
                moveTo(6f, 7f); lineTo(9f, 7f)
                moveTo(7.5f, 10f); lineTo(7.5f, 21f)
                // Knife
                moveTo(15f, 3f); lineTo(15f, 21f)
                moveTo(15f, 3f); curveTo(18.5f, 3f, 19f, 7f, 19f, 10f); lineTo(15f, 12f)
            }
        }
    }

    val Schedule: ImageVector by lazy {
        icon("Schedule") {
            strokePath(this) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f)
            }
        }
    }

    val Timer: ImageVector by lazy {
        icon("Timer") {
            strokePath(this) {
                moveTo(9f, 2f); lineTo(15f, 2f)
                moveTo(12f, 6f)
                arcTo(8f, 8f, 0f, true, true, 11.99f, 6f)
                moveTo(12f, 10f); lineTo(12f, 14f); lineTo(14.5f, 15.5f)
            }
        }
    }

    val AutoGraph: ImageVector by lazy {
        icon("AutoGraph") {
            strokePath(this) {
                moveTo(3f, 17f); lineTo(8.5f, 11.5f); lineTo(13f, 15f); lineTo(20f, 7f)
                moveTo(16f, 7f); lineTo(20f, 7f); lineTo(20f, 11f)
            }
        }
    }

    val BarChart: ImageVector by lazy {
        icon("BarChart") {
            strokePath(this, 2.4f) {
                moveTo(5f, 19f); lineTo(5f, 13f)
                moveTo(12f, 19f); lineTo(12f, 5f)
                moveTo(19f, 19f); lineTo(19f, 9f)
            }
        }
    }

    val PieChart: ImageVector by lazy {
        icon("PieChart") {
            strokePath(this) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, false, 21f, 12f)
                lineTo(12f, 12f); close()
                moveTo(14.5f, 3.5f)
                arcTo(9f, 9f, 0f, false, true, 20.5f, 9.5f)
                lineTo(14.5f, 9.5f); close()
            }
        }
    }

    val DirectionsRun: ImageVector by lazy {
        icon("DirectionsRun") {
            strokePath(this) {
                moveTo(14f, 4f); arcTo(1.5f, 1.5f, 0f, true, true, 13.99f, 4f)
                moveTo(7f, 10f); lineTo(11f, 8f); lineTo(14f, 10f); lineTo(17f, 9f)
                moveTo(12f, 9f); lineTo(10.5f, 14.5f); lineTo(6f, 18f)
                moveTo(10.5f, 14.5f); lineTo(15f, 16f); lineTo(16.5f, 20.5f)
            }
        }
    }

    val LocalDrink: ImageVector by lazy {
        icon("LocalDrink") {
            strokePath(this) {
                moveTo(12f, 3f)
                curveTo(12f, 3f, 6f, 10.2f, 6f, 14.5f)
                arcTo(6f, 6f, 0f, false, false, 18f, 14.5f)
                curveTo(18f, 10.2f, 12f, 3f, 12f, 3f)
                close()
            }
        }
    }

    val LocalFireDepartment: ImageVector by lazy {
        icon("LocalFireDepartment") {
            strokePath(this) {
                moveTo(12f, 3f)
                curveTo(15.5f, 7f, 18f, 10f, 18f, 14f)
                arcTo(6f, 6f, 0f, false, true, 6f, 14f)
                curveTo(6f, 11f, 8f, 9f, 9.5f, 7.5f)
                curveTo(9.5f, 9.5f, 10.8f, 10.5f, 12f, 10.5f)
                curveTo(12.5f, 8f, 12f, 5.5f, 12f, 3f)
                close()
            }
        }
    }

    val Eco: ImageVector by lazy {
        icon("Eco") {
            strokePath(this) {
                moveTo(19f, 5f)
                curveTo(11f, 5f, 5f, 10f, 5f, 19f)
                curveTo(14f, 19f, 19f, 13f, 19f, 5f)
                close()
                moveTo(5f, 19f); lineTo(13f, 11f)
            }
        }
    }

    val Sync: ImageVector by lazy {
        icon("Sync") {
            strokePath(this) {
                moveTo(20f, 11f); arcTo(8f, 8f, 0f, false, false, 6.3f, 6.3f)
                moveTo(4f, 13f); arcTo(8f, 8f, 0f, false, false, 17.7f, 17.7f)
                moveTo(17f, 4f); lineTo(20f, 11f); lineTo(15f, 9.5f)
                moveTo(7f, 20f); lineTo(4f, 13f); lineTo(9f, 14.5f)
            }
        }
    }

    val Remove: ImageVector by lazy {
        icon("Remove") {
            strokePath(this, 2.4f) {
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val ArrowDownward: ImageVector by lazy {
        icon("ArrowDownward") {
            strokePath(this, 2.2f) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(7f, 14f); lineTo(12f, 19f); lineTo(17f, 14f)
            }
        }
    }

    val ArrowUpward: ImageVector by lazy {
        icon("ArrowUpward") {
            strokePath(this, 2.2f) {
                moveTo(12f, 19f); lineTo(12f, 5f)
                moveTo(7f, 10f); lineTo(12f, 5f); lineTo(17f, 10f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        icon("ChevronLeft") {
            strokePath(this, 2.2f) {
                moveTo(15f, 6f); lineTo(9f, 12f); lineTo(15f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            strokePath(this, 2.2f) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }
    }

    val ContentCopy: ImageVector by lazy {
        icon("ContentCopy") {
            strokePath(this) {
                moveTo(9f, 9f); lineTo(19f, 9f); lineTo(19f, 20f); lineTo(9f, 20f); close()
                moveTo(15f, 9f); lineTo(15f, 5f); lineTo(5f, 5f); lineTo(5f, 16f); lineTo(9f, 16f)
            }
        }
    }

    val DeleteOutline: ImageVector by lazy {
        icon("DeleteOutline") {
            strokePath(this) {
                moveTo(5f, 7f); lineTo(19f, 7f)
                moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
                moveTo(7f, 7f); lineTo(8f, 20f); lineTo(16f, 20f); lineTo(17f, 7f)
            }
        }
    }

    val StarBorder: ImageVector by lazy {
        icon("StarBorder") {
            strokePath(this) {
                moveTo(12f, 3.5f); lineTo(14.6f, 8.8f); lineTo(20.5f, 9.6f)
                lineTo(16.2f, 13.8f); lineTo(17.2f, 19.6f); lineTo(12f, 16.8f)
                lineTo(6.8f, 19.6f); lineTo(7.8f, 13.8f); lineTo(3.5f, 9.6f)
                lineTo(9.4f, 8.8f); close()
            }
        }
    }

    val Book: ImageVector by lazy {
        icon("Book") {
            strokePath(this) {
                moveTo(4f, 5f); curveTo(7f, 4f, 10f, 4.5f, 12f, 6f)
                curveTo(14f, 4.5f, 17f, 4f, 20f, 5f); lineTo(20f, 18f)
                curveTo(17f, 17f, 14f, 17.5f, 12f, 19f)
                curveTo(10f, 17.5f, 7f, 17f, 4f, 18f); close()
                moveTo(12f, 6f); lineTo(12f, 19f)
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            strokePath(this) {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17f); lineTo(20f, 17f)
                moveTo(9f, 5f); lineTo(9f, 9f)
                moveTo(15f, 10f); lineTo(15f, 14f)
                moveTo(10f, 15f); lineTo(10f, 19f)
            }
        }
    }

    val AutoFixHigh: ImageVector by lazy {
        icon("AutoFixHigh") {
            strokePath(this) {
                moveTo(4f, 20f); lineTo(16f, 8f)
                moveTo(14f, 4f); lineTo(14f, 6f)
                moveTo(19f, 9f); lineTo(21f, 9f)
                moveTo(18f, 5f); lineTo(19.5f, 3.5f)
            }
        }
    }

    val Backup: ImageVector by lazy {
        icon("Backup") {
            strokePath(this) {
                moveTo(7f, 18f); lineTo(17f, 18f)
                arcTo(4f, 4f, 0f, false, false, 17.5f, 10.1f)
                arcTo(5.5f, 5.5f, 0f, false, false, 6.8f, 9.5f)
                arcTo(3.5f, 3.5f, 0f, false, false, 7f, 18f)
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            strokePath(this) {
                moveTo(12f, 4f); lineTo(12f, 15f)
                moveTo(8f, 11f); lineTo(12f, 15f); lineTo(16f, 11f)
                moveTo(5f, 19f); lineTo(19f, 19f)
            }
        }
    }

    val FileUpload: ImageVector by lazy {
        icon("FileUpload") {
            strokePath(this) {
                moveTo(12f, 15f); lineTo(12f, 4f)
                moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
                moveTo(5f, 19f); lineTo(19f, 19f)
            }
        }
    }

    val OpenInNew: ImageVector by lazy {
        icon("OpenInNew") {
            strokePath(this) {
                moveTo(14f, 5f); lineTo(19f, 5f); lineTo(19f, 10f)
                moveTo(11f, 13f); lineTo(19f, 5f)
                moveTo(19f, 14f); lineTo(19f, 19f); lineTo(5f, 19f); lineTo(5f, 5f); lineTo(10f, 5f)
            }
        }
    }

    val PhotoCamera: ImageVector by lazy {
        icon("PhotoCamera") {
            strokePath(this) {
                moveTo(4f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5.5f); lineTo(15f, 5.5f); lineTo(16.5f, 8f); lineTo(20f, 8f)
                lineTo(20f, 18.5f); lineTo(4f, 18.5f); close()
                moveTo(12f, 10f); arcTo(3.3f, 3.3f, 0f, true, true, 11.99f, 10f)
            }
        }
    }

    val PhotoLibrary: ImageVector by lazy {
        icon("PhotoLibrary") {
            strokePath(this) {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
                moveTo(9f, 9.5f); arcTo(1.2f, 1.2f, 0f, true, true, 8.99f, 9.5f)
                moveTo(5.5f, 17f); lineTo(10.5f, 12.5f); lineTo(14f, 15.5f); lineTo(16.5f, 13f); lineTo(19f, 17f)
            }
        }
    }

    val Public: ImageVector by lazy {
        icon("Public") {
            strokePath(this) {
                moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                moveTo(3.5f, 12f); lineTo(20.5f, 12f)
                moveTo(12f, 3f); curveTo(15f, 6f, 15f, 18f, 12f, 21f)
                moveTo(12f, 3f); curveTo(9f, 6f, 9f, 18f, 12f, 21f)
            }
        }
    }

    val Receipt: ImageVector by lazy {
        icon("Receipt") {
            strokePath(this) {
                moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 21f); lineTo(15f, 19f); lineTo(12f, 21f); lineTo(9f, 19f); lineTo(6f, 21f); close()
                moveTo(9f, 8f); lineTo(15f, 8f)
                moveTo(9f, 12f); lineTo(15f, 12f)
                moveTo(9f, 16f); lineTo(13f, 16f)
            }
        }
    }

    val Science: ImageVector by lazy {
        icon("Science") {
            strokePath(this) {
                moveTo(9f, 3f); lineTo(15f, 3f)
                moveTo(10f, 3f); lineTo(10f, 9f); lineTo(5f, 18.5f); lineTo(19f, 18.5f); lineTo(14f, 9f); lineTo(14f, 3f)
                moveTo(7.5f, 14.5f); lineTo(16.5f, 14.5f)
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        icon("Sparkle") {
            strokePath(this) {
                moveTo(12f, 3f); curveTo(12.5f, 8.5f, 15.5f, 11.5f, 21f, 12f)
                curveTo(15.5f, 12.5f, 12.5f, 15.5f, 12f, 21f)
                curveTo(11.5f, 15.5f, 8.5f, 12.5f, 3f, 12f)
                curveTo(8.5f, 11.5f, 11.5f, 8.5f, 12f, 3f); close()
            }
        }
    }

    val Visibility: ImageVector by lazy {
        icon("Visibility") {
            strokePath(this) {
                moveTo(2.5f, 12f); curveTo(5.5f, 7f, 18.5f, 7f, 21.5f, 12f)
                curveTo(18.5f, 17f, 5.5f, 17f, 2.5f, 12f)
                moveTo(12f, 9.5f); arcTo(2.5f, 2.5f, 0f, true, true, 11.99f, 9.5f)
            }
        }
    }

    val VisibilityOff: ImageVector by lazy {
        icon("VisibilityOff") {
            strokePath(this) {
                moveTo(3f, 3f); lineTo(21f, 21f)
                moveTo(10.5f, 7.2f); curveTo(15f, 6.8f, 19.2f, 8.8f, 21.5f, 12f)
                moveTo(2.5f, 12f); curveTo(4.8f, 15.2f, 9f, 17.2f, 13.5f, 16.8f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            strokePath(this) {
                moveTo(18f, 5.5f); arcTo(2.2f, 2.2f, 0f, true, true, 17.99f, 5.5f)
                moveTo(6f, 12f); arcTo(2.2f, 2.2f, 0f, true, true, 5.99f, 12f)
                moveTo(18f, 18.5f); arcTo(2.2f, 2.2f, 0f, true, true, 17.99f, 18.5f)
                moveTo(8f, 10.9f); lineTo(16f, 6.6f)
                moveTo(8f, 13.1f); lineTo(16f, 17.4f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        icon("Edit") {
            strokePath(this) {
                moveTo(4f, 20f); lineTo(8.5f, 19f); lineTo(19.2f, 8.3f)
                curveTo(20f, 7.5f, 20f, 6.2f, 19.2f, 5.4f)
                lineTo(18.6f, 4.8f)
                curveTo(17.8f, 4f, 16.5f, 4f, 15.7f, 4.8f)
                lineTo(5f, 15.5f); close()
                moveTo(13.8f, 6.7f); lineTo(17.3f, 10.2f)
            }
        }
    }

    val TextFields: ImageVector by lazy {
        icon("TextFields") {
            strokePath(this) {
                moveTo(3f, 6f); lineTo(15f, 6f)
                moveTo(9f, 6f); lineTo(9f, 19f)
                moveTo(13f, 11.5f); lineTo(21f, 11.5f)
                moveTo(17f, 11.5f); lineTo(17f, 19f)
            }
        }
    }
}
