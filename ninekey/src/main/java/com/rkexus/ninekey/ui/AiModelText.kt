package com.rkexus.ninekey.ui

import com.rkexus.ninekey.bridge.AiModelSpeed

/** Short name of how heavy a downloadable AI model is, shown beside its size. */
internal fun AiModelSpeed.label(): String = when (this) {
    AiModelSpeed.Fast -> "Fast"
    AiModelSpeed.Heavy -> "Heavy"
    AiModelSpeed.HighEnd -> "For high-end phones"
}

/** What that means for a game's first start. */
internal fun AiModelSpeed.firstStartHint(): String = when (this) {
    AiModelSpeed.Fast -> "The first start takes a little longer"
    AiModelSpeed.Heavy -> "The first start takes several minutes"
    AiModelSpeed.HighEnd -> "Made for the fastest phones; very slow on others"
}
