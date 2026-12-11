package com.the412banner.pocketfit

import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.the412banner.pocketfit.ui.AppRoot
import com.the412banner.pocketfit.ui.components.LocalAppDensity
import com.the412banner.pocketfit.ui.theme.FitTheme
import com.the412banner.pocketfit.work.UpdateWorker

/**
 * The app draws at one fixed size whatever display size or font size the system uses (the Display tab
 * changes both): the short screen side is always [DESIGN_SHORT_DP].
 */
private const val DESIGN_SHORT_DP = 480f

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UpdateWorker.schedule(applicationContext)
        setContent {
            val config = LocalConfiguration.current
            val shortPx = remember(config) { shortSidePx() }
            val density = Density(shortPx / DESIGN_SHORT_DP, 1f)
            CompositionLocalProvider(LocalDensity provides density, LocalAppDensity provides density) {
                FitTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { AppRoot() }
                }
            }
        }
    }

    private fun shortSidePx(): Int {
        val wm = getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            minOf(b.width(), b.height())
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            minOf(m.widthPixels, m.heightPixels)
        }
    }
}
