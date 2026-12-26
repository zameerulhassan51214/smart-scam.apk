package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.billing.BillingEvent
import com.example.data.model.AppThemeMode
import com.example.data.model.ScannerSettings
import com.example.ui.editor.DocumentEditorScreen
import com.example.ui.editor.DocumentEditorViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.navigation.DocumentRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.PrivacyPolicyRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.settings.PrivacyPolicyScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.SmartScanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as SmartScanApp).container
        setContent {
            val settings by appContainer.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = ScannerSettings()
            )
            val isDarkTheme = when (settings.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            SmartScanTheme(darkTheme = isDarkTheme) {
                LaunchedEffect(Unit) {
                    appContainer.billingManager.events.collect { event ->
                        if (event is BillingEvent.Message) {
                            Toast.makeText(this@MainActivity, event.text, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                SmartScanNavHost(
                    appContainer = appContainer,
                    isDarkTheme = isDarkTheme
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as SmartScanApp).container.billingManager.refreshOnResume()
    }
}

@Composable
private fun SmartScanNavHost(
    appContainer: AppContainer,
    isDarkTheme: Boolean
) {
    val navController = rememberNavController()
    val billingState by appContainer.billingManager.uiState.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = Modifier.fillMaxSize()
    ) {
        composable<HomeRoute> {
            val viewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(
                    repository = appContainer.documentRepository,
                    settingsRepository = appContainer.settingsRepository
                )
            )
            HomeScreen(
                viewModel = viewModel,
                billingState = billingState,
                isDarkTheme = isDarkTheme,
                onPurchasePro = appContainer.billingManager::launchPurchaseFlow,
                onRestorePro = appContainer.billingManager::restorePurchases,
                onOpenDocument = { docId ->
                    navController.navigate(DocumentRoute(documentId = docId))
                },
                onOpenSettings = {
                    navController.navigate(SettingsRoute)
                }
            )
        }

        composable<DocumentRoute> { backStackEntry ->
            val route: DocumentRoute = backStackEntry.toRoute()
            val viewModel: DocumentEditorViewModel = viewModel(
                factory = DocumentEditorViewModel.Factory(
                    documentId = route.documentId,
                    repository = appContainer.documentRepository,
                    settingsRepository = appContainer.settingsRepository
                )
            )
            DocumentEditorScreen(
                viewModel = viewModel,
                billingState = billingState,
                onPurchasePro = appContainer.billingManager::launchPurchaseFlow,
                onRestorePro = appContainer.billingManager::restorePurchases,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<SettingsRoute> {
            val viewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(
                    settingsRepository = appContainer.settingsRepository,
                    documentRepository = appContainer.documentRepository
                )
            )
            SettingsScreen(
                viewModel = viewModel,
                billingState = billingState,
                onPurchasePro = appContainer.billingManager::launchPurchaseFlow,
                onRestorePro = appContainer.billingManager::restorePurchases,
                onOpenPrivacyPolicy = {
                    navController.navigate(PrivacyPolicyRoute)
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<PrivacyPolicyRoute> {
            PrivacyPolicyScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
