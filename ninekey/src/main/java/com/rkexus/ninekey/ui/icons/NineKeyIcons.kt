package com.rkexus.ninekey.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Line icons copied from the design file (24×24, 2px round strokes).
 * Tint them with Icon(tint=…) / LocalContentColor like any Material icon.
 */
object NineKeyIcons {
    val Sort = icon("Sort", "M4 7h16M7 12h10M10 17h4")
    val Search = icon("Search", circle(11f, 11f, 7f), "M16.5 16.5L21 21")
    val Filter = icon("Filter", "M4 7h10M18 7h2M4 17h4M12 17h8", circle(16f, 7f, 2f), circle(10f, 17f, 2f))
    val Play = icon("Play", "M8 5v14l11-7z", filled = setOf(0))
    val Plus = icon("Plus", "M12 5v14M5 12h14")
    val Library = icon(
        "Library",
        roundRect(4f, 4f, 7f, 7f, 2f), roundRect(13f, 4f, 7f, 7f, 2f),
        roundRect(4f, 13f, 7f, 7f, 2f), roundRect(13f, 13f, 7f, 7f, 2f),
    )
    private const val HEART = "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z"
    val Heart = icon("Heart", HEART)
    val HeartFilled = icon("HeartFilled", HEART, filled = setOf(0))
    val Settings = icon(
        "Settings",
        circle(12f, 12f, 3.2f),
        "M12 2.5v3M12 18.5v3M4.6 4.6l2.1 2.1M17.3 17.3l2.1 2.1M2.5 12h3M18.5 12h3M4.6 19.4l2.1-2.1M17.3 6.7l2.1-2.1",
    )
    val File = icon("File", "M7 3h7l5 5v13H7zM14 3v5h5")
    val Folder = icon("Folder", "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
    val Back = icon("Back", "M15 5l-7 7 7 7")
    val Close = icon("Close", "M6 6l12 12M18 6L6 18")
    val Check = icon("Check", "M5 12l5 5 9-10")
    val ChevronRight = icon("ChevronRight", "M9 6l6 6-6 6")
    val Info = icon("Info", circle(12f, 12f, 9f), "M12 11v6M12 7.5v.5")
    val Alert = icon("Alert", circle(12f, 12f, 9f), "M12 7v6M12 16.5v.5")
    val Trash = icon("Trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val MoreVert = icon(
        "MoreVert", circle(12f, 5f, 1.4f), circle(12f, 12f, 1.4f), circle(12f, 19f, 1.4f),
        filled = setOf(0, 1, 2),
    )
    val Keypad = icon(
        "Keypad",
        *Array(9) { i -> roundRect(4f + 6f * (i % 3), 4f + 6f * (i / 3), 4f, 4f, if (i == 8) 2f else 1f) },
        filled = setOf(8),
    )
    val HomeAdd = icon("HomeAdd", "M4 11l8-7 8 7M6 9.5V20h5M18 9.5V13M15 18h6M18 15v6")

    // Game settings sheet (design 07)
    val Palette = icon(
        "Palette",
        "M12 3a9 9 0 1 0 0 18c1.2 0 2-.8 2-1.8 0-.5-.2-.9-.5-1.2-.3-.3-.5-.7-.5-1.2 0-1 .8-1.8 1.8-1.8H17a4 4 0 0 0 4-4C21 6.6 17 3 12 3z",
        circle(7.5f, 11f, 1f), circle(10f, 7f, 1f), circle(14.5f, 7f, 1f), filled = setOf(1, 2, 3),
    )
    val Resize = icon("Resize", "M4 9V4h5M4 4l6 6M20 15v5h-5M20 20l-6-6")
    val Grid = icon("Grid", "M4 4h16v16H4zM4 10h16M4 16h16M10 4v16M16 4v16")
    val Screen = icon("Screen", roundRect(3f, 6f, 18f, 12f, 2f))
    val Phone = icon("Phone", roundRect(6f, 3f, 12f, 18f, 2f))
    val Music = icon("Music", "M4 9h4l5-4v14l-5-4H4zM17 9l4 6M21 9l-4 6")
    val Vibration = icon("Vibration", roundRect(8f, 4f, 8f, 16f, 2f), "M4 8v8M20 8v8")
    val Undo = icon("Undo", "M9 14l-5-5 5-5M4 9h10a6 6 0 0 1 0 12h-3")

    // In game (designs 10, 11)
    val Pause = icon("Pause", "M8 5v14M16 5v14")
    val FastForward = icon("FastForward", "M4 6l8 6-8 6zM12 6l8 6-8 6z")
    val Mute = icon("Mute", "M4 9h4l5-4v14l-5-4H4zM17 9l4 6M21 9l-4 6")
    val Camera = icon("Camera", roundRect(3f, 7f, 18f, 13f, 3f), circle(12f, 13.5f, 3.5f), "M9 7l1.5-3h3L15 7")
    val Exit = icon("Exit", "M14 4h5v16h-5M10 8l-4 4 4 4M6 12h10")

    // Keypad editor (design 12)
    val Opacity = icon("Opacity", circle(12f, 12f, 9f), "M12 3a9 9 0 0 1 0 18z", filled = setOf(1))

    // App settings (design 16)
    val Sun = icon(
        "Sun",
        circle(12f, 12f, 4f),
        "M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4",
    )
    val Gamepad = icon(
        "Gamepad",
        roundRect(2f, 7f, 20f, 10f, 5f), "M7 10v4M5 12h4", circle(16f, 11f, 0.9f), circle(18f, 13f, 0.9f),
        filled = setOf(2, 3),
    )
    val Globe = icon("Globe", circle(12f, 12f, 9f), "M3 12h18", "M12 3c3 3 3 15 0 18", "M12 3c-3 3-3 15 0 18")
    val Cloud = icon("Cloud", "M7 18a4 4 0 0 1 0-8 5 5 0 0 1 9.6-1.5A3.5 3.5 0 1 1 17 18z")
    val ListView = icon(
        "ListView",
        roundRect(3f, 4.5f, 3f, 3f, 1f), roundRect(3f, 10.5f, 3f, 3f, 1f), roundRect(3f, 16.5f, 3f, 3f, 1f),
        "M10 6h11M10 12h11M10 18h11",
    )
    /** High-contrast keypad: a key with a bold outline (Opacity already uses the half circle). */
    val Contrast = icon("Contrast", roundRect(3f, 3f, 18f, 18f, 5f), roundRect(8f, 8f, 8f, 8f, 2f), filled = setOf(1))
    val TextSize = icon("TextSize", "M3 19l5-13 5 13M4.9 14h6.2", "M14 19l3.5-8 3.5 8M15.3 16h4.4")
    val Code = icon("Code", "M8 8l-4 4 4 4M16 8l4 4-4 4")
    /** Frame rate: a gauge with its needle. */
    val Sparkle = icon("Sparkle", "M12 3l2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2z", "M19 3v4M17 5h4")
    val Gauge = icon("Gauge", "M4.2 17A9 9 0 1 1 19.8 17", "M12 14l4-5", circle(12f, 14f, 1.5f), filled = setOf(2))
    /** Export backup: an arrow up out of a tray. */
    val Upload = icon("Upload", "M12 15V4M7.5 8.5L12 4l4.5 4.5", "M4 15v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3")
    /** Import backup: an arrow down into a tray. */
    val Download = icon("Download", "M12 4v11M7.5 10.5L12 15l4.5-4.5", "M4 15v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3")
    /** The keypad's Call key: a phone handset (End draws it turned down). */
    val Handset = icon(
        "Handset",
        "M6.5 3.5h3l1.5 4.5-2 1.5a11 11 0 0 0 5.5 5.5l1.5-2 4.5 1.5v3a2 2 0 0 1-2 2A16 16 0 0 1 4.5 5.5a2 2 0 0 1 2-2z",
    )
    val AlertCircle = icon("AlertCircle", circle(12f, 12f, 9f), "M12 7v6M12 16.5v.5")
}

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

private fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}" +
        "h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"

private fun icon(name: String, vararg paths: String, filled: Set<Int> = emptySet()): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEachIndexed { i, d ->
            addPath(
                pathData = addPathNodes(d),
                fill = if (i in filled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
