package com.rajatxo.coral.ui.foundation

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

val LocalSearchTrigger = staticCompositionLocalOf<() -> Unit> {
    {}
}

val LocalSearchOpen = staticCompositionLocalOf<State<Boolean>> {
    mutableStateOf(false)
}
