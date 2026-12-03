package com.rafi.jomi

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rafi.jomi.core.Motion
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.core.rememberReduceMotion
import com.rafi.jomi.data.db.LandCard
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.report.ReportData
import com.rafi.jomi.report.ReportLine
import com.rafi.jomi.ui.components.ShareReportSheet
import kotlinx.coroutines.launch
import com.rafi.jomi.ui.screens.area.AreaScreen
import com.rafi.jomi.ui.screens.cards.CardEditScreen
import com.rafi.jomi.ui.screens.cards.CardsListScreen
import com.rafi.jomi.ui.screens.converter.ConverterScreen
import com.rafi.jomi.ui.screens.home.HomeScreen
import com.rafi.jomi.ui.screens.length.LengthScreen
import com.rafi.jomi.ui.screens.price.PriceScreen
import com.rafi.jomi.ui.screens.scale.ScaleScreen
import com.rafi.jomi.ui.screens.settings.SettingsScreen
import com.rafi.jomi.ui.screens.share.ShareScreen

object JomiRoute {
    const val HOME = "home"
    const val CARDS = "cards"
    const val CARD_EDIT = "card_edit?cardId={cardId}&sqft={sqft}&profileId={profileId}"
    const val SETTINGS = "settings"
    const val CONVERTER = "converter"
    const val LENGTH = "length"
    const val AREA = "area"
    const val SHARE = "share"
    const val PRICE = "price"
    const val SCALE = "scale"

    fun cardEdit(
        cardId: Long = 0L,
        sqft: Double? = null,
        profileId: String? = null
    ): String {
        val sqftParam = sqft?.toString().orEmpty()
        val profileParam = profileId.orEmpty()
        return "card_edit?cardId=$cardId&sqft=$sqftParam&profileId=$profileParam"
    }
}

private val bottomNavRoutes = setOf(JomiRoute.HOME, JomiRoute.CARDS, JomiRoute.SETTINGS)

/**
 * Root navigation host and bottom navigation bar for the app.
 */
@Composable
fun JomiApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomNavRoutes

    val reduceMotion = rememberReduceMotion()
    val durationMs = Motion.duration(Motion.STANDARD_MS, reduceMotion)
    val slideOffsetPx = with(LocalDensity.current) { Motion.SCREEN_SLIDE_OFFSET.roundToPx() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val savedMessage = stringResource(R.string.history_saved)
    var sharingCard by remember { mutableStateOf<LandCard?>(null) }

    fun saveHistory(tool: String, title: String, summary: String) {
        if (title.isBlank()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            AppContainer.historyRepository.addHistory(tool = tool, title = title, summary = summary)
            snackbarHostState.showSnackbar(savedMessage)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == JomiRoute.HOME,
                        onClick = {
                            navController.navigate(JomiRoute.HOME) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = stringResource(R.string.nav_home)
                            )
                        },
                        label = { Text(text = stringResource(R.string.nav_home)) }
                    )
                    NavigationBarItem(
                        selected = currentRoute == JomiRoute.CARDS,
                        onClick = {
                            navController.navigate(JomiRoute.CARDS) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_nav_cards),
                                contentDescription = stringResource(R.string.nav_cards)
                            )
                        },
                        label = { Text(text = stringResource(R.string.nav_cards)) }
                    )
                    NavigationBarItem(
                        selected = currentRoute == JomiRoute.SETTINGS,
                        onClick = {
                            navController.navigate(JomiRoute.SETTINGS) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.nav_settings)
                            )
                        },
                        label = { Text(text = stringResource(R.string.nav_settings)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = JomiRoute.HOME,
                enterTransition = {
                    fadeIn(tween(durationMs, easing = Motion.StandardEasing)) +
                        slideInHorizontally(tween(durationMs, easing = Motion.StandardEasing)) {
                            slideOffsetPx
                        }
                },
                exitTransition = {
                    fadeOut(tween(durationMs, easing = Motion.StandardEasing)) +
                        slideOutHorizontally(tween(durationMs, easing = Motion.StandardEasing)) {
                            -slideOffsetPx
                        }
                },
                popEnterTransition = {
                    fadeIn(tween(durationMs, easing = Motion.StandardEasing)) +
                        slideInHorizontally(tween(durationMs, easing = Motion.StandardEasing)) {
                            -slideOffsetPx
                        }
                },
                popExitTransition = {
                    fadeOut(tween(durationMs, easing = Motion.StandardEasing)) +
                        slideOutHorizontally(tween(durationMs, easing = Motion.StandardEasing)) {
                            slideOffsetPx
                        }
                }
            ) {
                composable(JomiRoute.HOME) {
                    HomeScreen(
                        onOpenTool = { route ->
                            navController.navigate(route) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(JomiRoute.CARDS) {
                    CardsListScreen(
                        onCreateCard = {
                            navController.navigate(JomiRoute.cardEdit()) {
                                launchSingleTop = true
                            }
                        },
                        onOpenCard = { cardId ->
                            navController.navigate(JomiRoute.cardEdit(cardId = cardId)) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(
                    route = JomiRoute.CARD_EDIT,
                    arguments = listOf(
                        navArgument("cardId") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                        navArgument("sqft") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        navArgument("profileId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) {
                    CardEditScreen(
                        onBack = { navController.popBackStack() },
                        onShareCard = { card -> sharingCard = card }
                    )
                }
                composable(JomiRoute.SETTINGS) {
                    SettingsScreen(
                        onShowMessage = { message ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                snackbarHostState.showSnackbar(message)
                            }
                        }
                    )
                }
                composable(JomiRoute.CONVERTER) {
                    val toolTitle = stringResource(R.string.tool_converter)
                    ConverterScreen(
                        onBack = { navController.popBackStack() },
                        onSaveHistory = { inputText, unitId ->
                            val unitLabel = UnitEngine.findUnit(unitId)?.labelBn ?: unitId
                            if (inputText.isNotBlank()) {
                                saveHistory(
                                    tool = JomiRoute.CONVERTER,
                                    title = "$inputText $unitLabel",
                                    summary = toolTitle
                                )
                            }
                        },
                        onAddToCard = { sqft, profileId ->
                            navController.navigate(
                                JomiRoute.cardEdit(sqft = sqft, profileId = profileId)
                            ) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(JomiRoute.LENGTH) {
                    val toolTitle = stringResource(R.string.tool_length)
                    LengthScreen(
                        onBack = { navController.popBackStack() },
                        onSaveHistory = { inputText, unitId ->
                            val unitLabel = UnitEngine.findUnit(unitId)?.labelBn ?: unitId
                            if (inputText.isNotBlank()) {
                                saveHistory(
                                    tool = JomiRoute.LENGTH,
                                    title = "$inputText $unitLabel",
                                    summary = toolTitle
                                )
                            }
                        }
                    )
                }
                composable(JomiRoute.AREA) {
                    val toolTitle = stringResource(R.string.tool_area)
                    val sqftUnitLabel = stringResource(R.string.unit_sqft_label)
                    AreaScreen(
                        onBack = { navController.popBackStack() },
                        onSaveHistory = { sqft, _ ->
                            val formatted = NumberFormat.formatResult(sqft, banglaDigits = true)
                            saveHistory(
                                tool = JomiRoute.AREA,
                                title = "$formatted $sqftUnitLabel",
                                summary = toolTitle
                            )
                        },
                        onAddToCard = { sqft, profileId ->
                            navController.navigate(
                                JomiRoute.cardEdit(sqft = sqft, profileId = profileId)
                            ) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(JomiRoute.SHARE) {
                    ShareScreen(
                        onBack = { navController.popBackStack() },
                        onSaveHistory = { totalText, allocatedText ->
                            saveHistory(
                                tool = JomiRoute.SHARE,
                                title = totalText,
                                summary = allocatedText
                            )
                        }
                    )
                }
                composable(JomiRoute.PRICE) {
                    PriceScreen(
                        onBack = { navController.popBackStack() },
                        onSaveHistory = { areaText, resultText ->
                            saveHistory(
                                tool = JomiRoute.PRICE,
                                title = areaText,
                                summary = resultText
                            )
                        }
                    )
                }
                composable(JomiRoute.SCALE) {
                    val toolTitle = stringResource(R.string.tool_scale)
                    ScaleScreen(
                        onBack = { navController.popBackStack() },
                        onSaveHistory = { scaleText, summary ->
                            saveHistory(
                                tool = JomiRoute.SCALE,
                                title = "$toolTitle: $scaleText",
                                summary = summary
                            )
                        }
                    )
                }
            }
        }
    }

    sharingCard?.let { card ->
        val inputs = buildList {
            if (card.mouza.isNotBlank()) {
                add(ReportLine(label = stringResource(R.string.card_field_mouza), value = card.mouza))
            }
            if (card.dagNo.isNotBlank()) {
                add(ReportLine(label = stringResource(R.string.card_field_dag), value = card.dagNo))
            }
            if (card.khatianNo.isNotBlank()) {
                add(ReportLine(label = stringResource(R.string.card_field_khatian), value = card.khatianNo))
            }
        }
        val results = if (card.areaSqft > 0.0) {
            listOf(
                ReportLine(
                    label = stringResource(R.string.unit_sqft_label),
                    value = NumberFormat.formatResult(card.areaSqft, banglaDigits = true)
                )
            )
        } else {
            emptyList()
        }
        val reportData = ReportData(
            title = card.title,
            inputs = inputs,
            results = results,
            note = card.note.takeIf { it.isNotBlank() }
        )
        ShareReportSheet(
            reportData = reportData,
            onDismiss = { sharingCard = null }
        )
    }
}
