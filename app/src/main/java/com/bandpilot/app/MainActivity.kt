package com.bandpilot.app

import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bandpilot.app.data.local.UserEntitlementState
import com.bandpilot.app.ui.components.LiquidGlassBackdrop
import com.bandpilot.app.ui.navigation.BandPilotNavHost
import com.bandpilot.app.ui.theme.BandPilotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        window.setFormat(PixelFormat.RGBA_8888)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                val interpolator = AccelerateDecelerateInterpolator()
                splashScreenView.iconView?.animate()
                    ?.scaleX(1.14f)
                    ?.scaleY(1.14f)
                    ?.alpha(0f)
                    ?.setDuration(240L)
                    ?.setInterpolator(interpolator)
                    ?.start()
                splashScreenView.animate()
                    .alpha(0f)
                    .setDuration(260L)
                    .setInterpolator(interpolator)
                    .withEndAction { splashScreenView.remove() }
                    .start()
            }
        }

        val appContainer = (application as BandPilotApplication).appContainer
        appContainer.handleAuthDeepLink(intent?.data)

        setContent {
            val entitlement by appContainer.userPreferencesRepository.entitlementState
                .collectAsStateWithLifecycle(initialValue = UserEntitlementState())

            LaunchedEffect(entitlement.soundEffectsEnabled) {
                appContainer.soundFeedback.setSoundEnabled(entitlement.soundEffectsEnabled)
            }

            BandPilotTheme(
                darkTheme = entitlement.isDarkTheme,
                soundFeedback = appContainer.soundFeedback
            ) {
                LiquidGlassBackdrop(modifier = Modifier.fillMaxSize()) {
                    BandPilotNavHost(appContainer = appContainer)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val appContainer = (application as BandPilotApplication).appContainer
        appContainer.handleAuthDeepLink(intent.data)
    }
}
