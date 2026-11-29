package com.marksnd.foldstandby.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/** Shared full-screen geometry for the live screen and the scaled layout preview. */
@Composable
internal fun StandbyContentFrame(
    cutout: PaddingValues,
    range: Dp,
    shift: IntOffset = IntOffset.Zero,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(cutout).padding(range).offset { shift }) { content() }
}
