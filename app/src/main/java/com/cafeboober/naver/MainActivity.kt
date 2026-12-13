package com.cafeboober.naver

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cafeboober.naver.app.MainViewModel
import com.cafeboober.naver.app.ui.CafeTheme
import com.cafeboober.naver.app.ui.Root

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private val locationPerm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) vm.startLocation()
    }
    private val pickGpx = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importGpx) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            CafeTheme {
                Root(
                    vm = vm,
                    requestLocation = ::requestLocation,
                    pickGpx = { pickGpx.launch(arrayOf("application/gpx+xml", "application/octet-stream", "text/xml", "*/*")) },
                )
            }
        }
        requestLocation()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleIntent(intent) }

    private fun handleIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_VIEW) i.data?.let(vm::importGpx)
    }

    private fun requestLocation() = locationPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))

    override fun onResume() { super.onResume(); vm.c.media.start() }
    override fun onPause() { super.onPause(); vm.c.media.stop() }
}
