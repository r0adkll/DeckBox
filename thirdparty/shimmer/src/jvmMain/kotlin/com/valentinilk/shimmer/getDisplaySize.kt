package com.valentinilk.shimmer

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.toSize

// Changed from upstream, which asks AWT for the size of the screen. That throws where there is no display, as on CI.
@Composable
actual fun getDisplaySize(): Size = LocalWindowInfo.current.containerSize.toSize()
