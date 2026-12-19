package com.rkexus.ninekey.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Preview-only sheet of the NineKey tokens, to compare against the design file. */
@Preview(widthDp = 390, heightDp = 1100)
@Composable
private fun ThemeShowcasePreview() {
    NineKeyTheme {
        val c = MaterialTheme.colorScheme
        val t = MaterialTheme.typography
        val s = MaterialTheme.shapes
        Column(
            Modifier.background(c.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Library", style = t.headlineLarge, color = c.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Swatch(c.background, "bg")
                Swatch(c.surfaceContainerLow, "low")
                Swatch(c.surfaceContainer, "cont")
                Swatch(c.surfaceContainerHigh, "high")
                Swatch(c.surfaceContainerHighest, "highest")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Swatch(c.primary, "primary")
                Swatch(c.secondaryContainer, "key")
                Swatch(c.tertiary, "paper")
                Swatch(c.errorContainer, "errCont")
                Swatch(c.outline, "outline")
            }
            Sample("displayMedium 44", t.displayMedium)
            Sample("headlineLarge 36", t.headlineLarge)
            Sample("headlineMedium 34", t.headlineMedium)
            Sample("headlineSmall 28", t.headlineSmall)
            Sample("titleLarge 22", t.titleLarge)
            Sample("titleMedium 20", t.titleMedium)
            Sample("titleSmall 17 Inter", t.titleSmall)
            Sample("bodyLarge 16", t.bodyLarge)
            Sample("bodyMedium 15", t.bodyMedium)
            Sample("bodySmall 13", t.bodySmall)
            Sample("labelLarge 16", t.labelLarge)
            Sample("labelSmall 12", t.labelSmall)
            Text("CONTINUE PLAYING", style = NineKeyOverline, color = c.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Corner(s.small); Corner(s.medium); Corner(s.large)
                Corner(s.largeIncreased); Corner(s.extraLarge); Corner(s.extraLargeIncreased)
            }
        }
    }
}

@Composable
private fun Swatch(color: Color, label: String) {
    Column {
        Box(Modifier.size(64.dp, 40.dp).background(color, MaterialTheme.shapes.small))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Sample(label: String, style: TextStyle) {
    Text(label, style = style, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun Corner(shape: Shape) {
    Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.secondaryContainer, shape))
}
