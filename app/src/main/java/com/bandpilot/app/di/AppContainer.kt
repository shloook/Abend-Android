package com.bandpilot.app.di

import android.content.Context
import android.net.Uri
import androidx.room.Room
import com.bandpilot.app.BuildConfig
import com.bandpilot.app.audio.AndroidSoundFeedback
import com.bandpilot.app.audio.SoundFeedback
import com.bandpilot.app.data.BffSessionCoordinator
import com.bandpilot.app.data.billing.BffEntitlementGateway
import com.bandpilot.app.data.billing.BillingGateway
import com.bandpilot.app.data.local.AttemptRepository
import com.bandpilot.app.data.local.BandPilotDatabase
import com.bandpilot.app.data.local.DataStoreUserPreferencesRepository
import com.bandpilot.app.data.local.RoomAttemptRepository
import com.bandpilot.app.data.local.UserPreferencesRepository
import com.bandpilot.app.data.prompts.BffPromptRepository
import com.bandpilot.app.data.prompts.PromptRepository
import com.bandpilot.app.data.remote.BffApiClient
import com.bandpilot.app.data.remote.BffGateway
import com.bandpilot.app.speech.AndroidSpeechCaptureController
import com.bandpilot.app.speech.SpeechCaptureController
import io.ktor.client.engine.android.Android
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionTokenRef = AtomicReference<String?>(null)

    val database: BandPilotDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            BandPilotDatabase::class.java,
            "bandpilot.db"
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(appContext)
    }

    val bffGateway: BffGateway by lazy {
        BffApiClient(
            baseUrl = BuildConfig.BFF_BASE_URL,
            engine = Android.create(),
            tokenProvider = { sessionTokenRef.get() },
            appVersionHeader = "bandpilot-android/${BuildConfig.VERSION_NAME}"
        )
    }

    val promptRepository: PromptRepository by lazy {
        BffPromptRepository(bffGateway)
    }

    val attemptRepository: AttemptRepository by lazy {
        RoomAttemptRepository(
            attemptDao = database.attemptDao(),
            mistakeLogDao = database.mistakeLogDao(),
            bffCacheSyncDao = database.bffCacheSyncDao()
        )
    }

    val sessionCoordinator: BffSessionCoordinator by lazy {
        BffSessionCoordinator(
            bffGateway = bffGateway,
            preferencesRepository = userPreferencesRepository,
            attemptRepository = attemptRepository,
            promptRepository = promptRepository,
            tokenRef = sessionTokenRef
        )
    }

    val billingGateway: BillingGateway by lazy {
        BffEntitlementGateway(preferencesRepository = userPreferencesRepository)
    }

    val soundFeedback: SoundFeedback by lazy {
        AndroidSoundFeedback(appContext)
    }

    fun initializeAppSession() {
        billingGateway.initialize()
        appScope.launch {
            sessionCoordinator.initializeOnLaunch()
        }
    }

    fun handleAuthDeepLink(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme == "bandpilot" && uri.host == "auth" && uri.path?.startsWith("/callback") == true) {
            val ticket = uri.getQueryParameter("ticket")
            val error = uri.getQueryParameter("error")
            appScope.launch {
                sessionCoordinator.handleGoogleCallbackParams(ticket = ticket, error = error)
            }
        }
    }

    fun createSpeechCaptureController(): SpeechCaptureController =
        AndroidSpeechCaptureController(appContext)
}
