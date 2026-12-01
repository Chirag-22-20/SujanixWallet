package com.sujanix.wallet.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.screens.auth.ExistingAccountScreen
import com.sujanix.wallet.ui.screens.auth.ForgotMpinScreen
import com.sujanix.wallet.ui.screens.auth.LoginScreen
import com.sujanix.wallet.ui.screens.auth.ReAuthScreen
import com.sujanix.wallet.ui.screens.auth.SetMpinScreen
import com.sujanix.wallet.ui.screens.collect.BillDetailsScreen
import com.sujanix.wallet.ui.screens.collect.CollectEnterScreen
import com.sujanix.wallet.ui.screens.collect.CollectViewModel
import com.sujanix.wallet.ui.screens.collect.ProcessingScreen
import com.sujanix.wallet.ui.screens.collect.ReceiptScreen
import com.sujanix.wallet.ui.screens.home.MainActions
import com.sujanix.wallet.ui.screens.home.MainScreen
import com.sujanix.wallet.ui.screens.onboarding.OtpScreen
import com.sujanix.wallet.ui.screens.onboarding.RegisterDetailsScreen
import com.sujanix.wallet.ui.screens.onboarding.RegisterKycScreen
import com.sujanix.wallet.ui.screens.onboarding.RegistrationViewModel
import com.sujanix.wallet.ui.screens.onboarding.WalletReadyScreen
import com.sujanix.wallet.ui.screens.onboarding.WelcomeScreen
import com.sujanix.wallet.ui.screens.wallet.AddFundsScreen
import com.sujanix.wallet.ui.screens.wallet.StatementScreen
import com.sujanix.wallet.ui.components.StepHeader
import kotlinx.coroutines.launch

private const val ANIM = 320

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideIn() =
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(ANIM)) + fadeIn(tween(ANIM))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideOut() =
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(ANIM), targetOffset = { it / 4 }) + fadeOut(tween(ANIM / 2))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slidePopIn() =
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(ANIM), initialOffset = { it / 4 }) + fadeIn(tween(ANIM))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slidePopOut() =
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(ANIM)) + fadeOut(tween(ANIM / 2))

/** Clears the whole back stack and goes to [route]. */
private fun NavHostController.resetTo(route: Any) = navigate(route) {
    popUpTo(graph.id) { inclusive = true }
    launchSingleTop = true
}

@Composable
fun AppNavHost(startDestination: Any, navController: NavHostController = rememberNavController()) {
    val container = appContainer()
    val agent by container.authRepository.agent.collectAsState()
    val unlocked by container.session.unlocked.collectAsState()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()

    // When the session locks (manually or after inactivity), return to the MPIN screen.
    val wasUnlocked = remember { booleanArrayOf(unlocked) }
    LaunchedEffect(unlocked) {
        if (wasUnlocked[0] && !unlocked && agent != null) navController.resetTo(Login)
        wasUnlocked[0] = unlocked
    }

    val actions = MainActions(
        collectBill = { navController.navigate(CollectGraph) },
        addFunds = { navController.navigate(AddFunds()) },
        statement = { navController.navigate(Statement) },
        openReceipt = { id -> navController.navigate(Receipt(id)) },
        changeMpin = { navController.navigate(SetMpin(reset = true)) },
        lock = { container.session.lock() },
        signedOut = { navController.resetTo(Welcome) },
    )

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { slideIn() },
        exitTransition = { slideOut() },
        popEnterTransition = { slidePopIn() },
        popExitTransition = { slidePopOut() },
    ) {
        composable<Welcome> {
            WelcomeScreen(
                onRegister = { navController.navigate(RegisterGraph) },
                onHaveAccount = { navController.navigate(ExistingAccount) },
            )
        }

        navigation<RegisterGraph>(startDestination = RegisterDetails) {
            composable<RegisterDetails> { entry ->
                val vm = registrationVm(navController, entry)
                RegisterDetailsScreen(vm, onBack = { navController.popBackStack() }, onContinue = { navController.navigate(RegisterKyc) })
            }
            composable<RegisterKyc> { entry ->
                val vm = registrationVm(navController, entry)
                RegisterKycScreen(vm, onBack = { navController.popBackStack() }, onOtpSent = { navController.navigate(RegisterOtp) })
            }
            composable<RegisterOtp> { entry ->
                val vm = registrationVm(navController, entry)
                LaunchedEffect(Unit) { vm.ensureOtpSession() }
                OtpScreen(
                    otp = vm.otp,
                    header = { StepHeader(3, 3, onBack = { navController.popBackStack() }) },
                    title = "Verify your mobile",
                    buttonText = "Verify & create account",
                    onVerify = { vm.verifyAndRegister { navController.resetTo(WalletReady) } },
                    onChangeNumber = { navController.popBackStack(RegisterDetails, inclusive = false) },
                )
            }
        }

        composable<ExistingAccount> {
            ExistingAccountScreen(
                onBack = { navController.popBackStack() },
                onSignedIn = { navController.resetTo(SetMpin(reset = true)) },
            )
        }

        composable<WalletReady> {
            WalletReadyScreen(onSetMpin = { navController.resetTo(SetMpin(reset = false)) })
        }

        composable<SetMpin> { entry ->
            val route = entry.toRoute<SetMpin>()
            val previous = navController.previousBackStackEntry
            val fromMain = previous?.destination?.hasRoute<Main>() == true
            SetMpinScreen(
                reset = route.reset,
                onBack = if (previous != null) ({ navController.popBackStack() }) else null,
                onSaved = {
                    if (fromMain) {
                        navController.popBackStack()
                        scope.launch { snackbar.showSnackbar("MPIN updated") }
                    } else {
                        navController.resetTo(Main)
                    }
                },
            )
        }

        composable<Login> {
            LoginScreen(
                onLoggedIn = { navController.resetTo(Main) },
                onReauth = { navController.navigate(ReAuth) },
                onForgotMpin = { navController.navigate(ForgotMpin) },
                onSignedOut = { navController.resetTo(Welcome) },
            )
        }

        composable<ForgotMpin> {
            ForgotMpinScreen(
                onBack = { navController.popBackStack() },
                onVerified = {
                    navController.navigate(SetMpin(reset = true)) {
                        popUpTo<ForgotMpin> { inclusive = true }
                    }
                },
            )
        }

        composable<ReAuth> {
            ReAuthScreen(
                onBack = { navController.popBackStack() },
                onVerified = { navController.resetTo(Main) },
            )
        }

        composable<Main>(enterTransition = { fadeIn(tween(ANIM)) }, popEnterTransition = { fadeIn(tween(ANIM)) }) {
            MainScreen(actions)
        }

        navigation<CollectGraph>(startDestination = CollectEnter) {
            composable<CollectEnter> { entry ->
                val vm = collectVm(navController, entry)
                CollectEnterScreen(vm, onBack = { navController.popBackStack() }, onBillFetched = { navController.navigate(CollectBill) })
            }
            composable<CollectBill> { entry ->
                val vm = collectVm(navController, entry)
                BillDetailsScreen(
                    vm,
                    onBack = { navController.popBackStack() },
                    onAddFunds = { suggest -> navController.navigate(AddFunds(suggest)) },
                    onViewReceipt = { id -> navController.navigate(Receipt(id)) },
                    onConfirmed = {
                        vm.startPayment()
                        navController.navigate(CollectProcessing)
                    },
                )
            }
            composable<CollectProcessing> { entry ->
                val vm = collectVm(navController, entry)
                ProcessingScreen(
                    vm,
                    onDone = { id ->
                        navController.navigate(Receipt(id, fresh = true)) {
                            popUpTo<CollectGraph> { inclusive = true }
                        }
                    },
                    onBackToBill = { navController.popBackStack() },
                )
            }
        }

        composable<Receipt> { entry ->
            val route = entry.toRoute<Receipt>()
            ReceiptScreen(
                collectionId = route.collectionId,
                fresh = route.fresh,
                onClose = { if (!navController.popBackStack()) navController.resetTo(Main) },
                onCollectNext = {
                    navController.navigate(CollectGraph) {
                        popUpTo<Main> { inclusive = false }
                    }
                },
            )
        }

        composable<AddFunds> { entry ->
            val route = entry.toRoute<AddFunds>()
            AddFundsScreen(suggestPaise = route.suggestPaise, onBack = { navController.popBackStack() })
        }

        composable<Statement> {
            StatementScreen(onBack = { navController.popBackStack() })
        }
    }
}

@Composable
private fun registrationVm(navController: NavHostController, entry: NavBackStackEntry): RegistrationViewModel {
    val parent = remember(entry) { navController.getBackStackEntry<RegisterGraph>() }
    return sxSavedViewModel(parent) { c, saved -> RegistrationViewModel(c.authRepository, saved) }
}

@Composable
private fun collectVm(navController: NavHostController, entry: NavBackStackEntry): CollectViewModel {
    val parent = remember(entry) { navController.getBackStackEntry<CollectGraph>() }
    return sxSavedViewModel(parent) { c, saved -> CollectViewModel(c.billRepository, saved) }
}
