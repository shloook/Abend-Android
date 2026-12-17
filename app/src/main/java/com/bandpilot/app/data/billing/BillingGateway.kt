package com.bandpilot.app.data.billing

import android.app.Activity
import com.bandpilot.app.BuildConfig
import com.bandpilot.app.data.local.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BillingProductInfo(
    val productId: String = BillingConstants.EXAM_PASS_PRODUCT_ID,
    val formattedPrice: String = "$0.00 (Testing Open)",
    val title: String = "BandPilot Exam Pass (Open via BFF)",
    val isLoadedFromStore: Boolean = true
)

sealed interface BillingOutcome {
    data object Unlocked : BillingOutcome
    data object Cancelled : BillingOutcome
    data object NoPurchaseFound : BillingOutcome
    data class Error(val message: String) : BillingOutcome
}

object BillingConstants {
    const val EXAM_PASS_PRODUCT_ID = "exam_pass_lifetime"
    const val EXAM_PASS_ENTITLEMENT_ID = "exam_pass"
}

interface BillingGateway {
    val productInfo: StateFlow<BillingProductInfo>
    val isSdkConfigured: Boolean
    fun initialize()
    suspend fun refreshProductInfo()
    suspend fun refreshEntitlement()
    suspend fun purchaseExamPass(activity: Activity): BillingOutcome
    suspend fun restorePurchases(): BillingOutcome
    suspend fun toggleDebugMockPurchase(enabled: Boolean)
    suspend fun simulateDebugRestore(): BillingOutcome
    suspend fun resetDebugTrials()
}

/**
 * BFF-backed entitlement gateway. All sessions on Writing & Speaking remain unlocked
 * in this release, keeping third-party billing SDK keys and endpoints off the client APK.
 */
class BffEntitlementGateway(
    private val preferencesRepository: UserPreferencesRepository
) : BillingGateway {

    private val _productInfo = MutableStateFlow(BillingProductInfo())
    override val productInfo: StateFlow<BillingProductInfo> = _productInfo.asStateFlow()

    override val isSdkConfigured: Boolean = true

    override fun initialize() = Unit

    override suspend fun refreshProductInfo() = Unit

    override suspend fun refreshEntitlement() {
        preferencesRepository.setExamPassUnlocked(true)
    }

    override suspend fun purchaseExamPass(activity: Activity): BillingOutcome {
        preferencesRepository.setExamPassUnlocked(true)
        return BillingOutcome.Unlocked
    }

    override suspend fun restorePurchases(): BillingOutcome {
        preferencesRepository.setExamPassUnlocked(true)
        return BillingOutcome.Unlocked
    }

    override suspend fun toggleDebugMockPurchase(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        preferencesRepository.setDebugMockPurchaseEnabled(enabled)
    }

    override suspend fun simulateDebugRestore(): BillingOutcome {
        if (!BuildConfig.DEBUG) return BillingOutcome.Error("Unavailable in release builds.")
        preferencesRepository.setDebugMockPurchaseEnabled(true)
        return BillingOutcome.Unlocked
    }

    override suspend fun resetDebugTrials() {
        if (!BuildConfig.DEBUG) return
        preferencesRepository.resetFreeTrialsForDebug()
    }
}
