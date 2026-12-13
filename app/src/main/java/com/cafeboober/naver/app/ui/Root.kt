package com.cafeboober.naver.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cafeboober.naver.app.MainViewModel

@Composable
fun Root(vm: MainViewModel, requestLocation: () -> Unit, pickGpx: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    if (!ui.setupDone) SetupScreen(vm, requestLocation)
    else MainScreen(vm, pickGpx)
}
