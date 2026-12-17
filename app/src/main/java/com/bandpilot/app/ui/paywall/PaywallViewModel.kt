package com.bandpilot.app.ui.paywall

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bandpilot.app.data.billing.BillingGateway
import com.bandpilot.app.data.billing.BillingOutcome
import com.bandpilot.app.data.billing.BillingProductInfo
import com.bandpilot.app.data.local.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PaywallUiState(
    val productInfo: BillingProductInfo = BillingProductInfo(),
    val isExamPassUnlocked: Boolean = false,
    val isDebugMockEnabled: Boolean = false,
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

class PaywallViewModel(
    private val billingGateway: BillingGateway,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val isProcessing = MutableStateFlow(false)
    private val feedback = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val uiState: StateFlow<PaywallUiState> = combine(
        billingGateway.productInfo,
        preferencesRepository.entitlementState,
        isProcessing,
        feedback
    ) { productInfo, entitlement, processing, (message, isErr) ->
        PaywallUiState(
            productInfo = productInfo,
            isExamPassUnlocked = entitlement.hasExamPass,
            isDebugMockEnabled = entitlement.debugMockPurchaseEnabled,
            isProcessing = processing,
            statusMessage = message,
            isError = isErr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PaywallUiState()
    )

    init {
        viewModelScope.launch {
            billingGateway.refreshProductInfo()
        }
    }

    fun onPurchaseClicked(activity: Activity?, onUnlocked: () -> Unit) {
        if (activity == null || isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            feedback.value = null to false
            when (val outcome = billingGateway.purchaseExamPass(activity)) {
                BillingOutcome.Unlocked -> {
                    feedback.value = "Exam Pass unlocked! All mocks are now unlimited." to false
                    isProcessing.value = false
                    onUnlocked()
                }
                BillingOutcome.Cancelled -> {
                    isProcessing.value = false
                }
                BillingOutcome.NoPurchaseFound -> {
                    feedback.value = "No active purchase found." to true
                    isProcessing.value = false
                }
                is BillingOutcome.Error -> {
                    feedback.value = outcome.message to true
                    isProcessing.value = false
                }
            }
        }
    }

    fun onRestoreClicked(onUnlocked: () -> Unit) {
        if (isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            feedback.value = null to false
            when (val outcome = billingGateway.restorePurchases()) {
                BillingOutcome.Unlocked -> {
                    feedback.value = "Exam Pass restored successfully." to false
                    isProcessing.value = false
                    onUnlocked()
                }
                BillingOutcome.NoPurchaseFound -> {
                    feedback.value = "No previous Exam Pass purchase was found for this Play account." to true
                    isProcessing.value = false
                }
                BillingOutcome.Cancelled -> {
                    isProcessing.value = false
                }
                is BillingOutcome.Error -> {
                    feedback.value = outcome.message to true
                    isProcessing.value = false
                }
            }
        }
    }

    fun onDebugTogglePurchase(enabled: Boolean, onUnlocked: () -> Unit) {
        viewModelScope.launch {
            billingGateway.toggleDebugMockPurchase(enabled)
            if (enabled) {
                feedback.value = "Debug Exam Pass enabled locally." to false
                onUnlocked()
            } else {
                feedback.value = "Debug Exam Pass disabled." to false
            }
        }
    }

    fun onDebugSimulateRestore(onUnlocked: () -> Unit) {
        viewModelScope.launch {
            billingGateway.simulateDebugRestore()
            feedback.value = "Debug Restore applied." to false
            onUnlocked()
        }
    }

    fun onDebugResetTrials() {
        viewModelScope.launch {
            billingGateway.resetDebugTrials()
            feedback.value = "Free Writing & Speaking mocks reset." to false
        }
    }

    fun clearMessage() {
        feedback.value = null to false
    }

    class Factory(
        private val billingGateway: BillingGateway,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PaywallViewModel(
                billingGateway = billingGateway,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
