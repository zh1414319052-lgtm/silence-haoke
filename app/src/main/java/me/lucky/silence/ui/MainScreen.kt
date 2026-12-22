package me.lucky.silence.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.lucky.silence.AppDatabase
import me.lucky.silence.NumberRuleType
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.ScheduleMode
import me.lucky.silence.Utils
import me.lucky.silence.screening.EffectiveScreeningMode
import me.lucky.silence.screening.RegexMatcher
import me.lucky.silence.screening.ScheduleEvaluator
import me.lucky.silence.ui.common.Route
import me.lucky.silence.ui.common.ToggleableButton
import me.lucky.silence.ui.theme.PrecisionActionButton
import me.lucky.silence.ui.theme.PrecisionBadge
import me.lucky.silence.ui.theme.PrecisionBadgeStyle
import me.lucky.silence.ui.theme.PrecisionButtonStyle
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionChevron
import me.lucky.silence.ui.theme.PrecisionDialog
import me.lucky.silence.ui.theme.PrecisionHardwareSwitch
import me.lucky.silence.ui.theme.PrecisionIconButton
import me.lucky.silence.ui.theme.PrecisionStatusLed
import me.lucky.silence.ui.theme.PrecisionTopBar
import me.lucky.silence.ui.theme.SilenceTheme
import me.lucky.silence.ui.theme.SilenceThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Module(
    val name: Int,
    val description: Int,
    val summary: String? = null,
    val badgeStyle: PrecisionBadgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
    val getPreference: (() -> Boolean)? = null,
    val setPreference: ((Boolean) -> Unit)? = null,
    val navigation: (() -> Unit)? = null,
)

@Composable
fun MainScreen(
    ctx: Context,
    prefs: Preferences,
    onNavigateToLists: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onNavigateToContacted: () -> Unit,
    onNavigateToGroups: () -> Unit,
    onNavigateToRepeated: () -> Unit,
    onNavigateToMessages: () -> Unit,
    onNavigateToSim: () -> Unit,
    onNavigateToExtra: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToRegex: () -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    val blockEnabledToast = stringResource(R.string.block_enabled)
    val blockDisabledToast = stringResource(R.string.block_disabled)
    val roleRequiredToast = stringResource(R.string.role_required_toast)
    val blockContactsHint = stringResource(R.string.block_contacts_permission_hint)
    val pauseResumedToast = stringResource(R.string.pause_resumed_toast)

    var refreshTick by remember { mutableIntStateOf(0) }
    var isEnabled by remember { mutableStateOf(prefs.isEnabled) }
    var isBlockEnabled by remember { mutableStateOf(prefs.isBlockEnabled) }
    var hasCallScreeningRole by remember { mutableStateOf(Utils.hasCallScreeningRole(ctx)) }
    var isRepeatedEnabled by remember { mutableStateOf(prefs.isRepeatedEnabled) }
    var isRegexEnabled by remember { mutableStateOf(prefs.isRegexEnabled) }
    var pauseUntilMillis by remember { mutableLongStateOf(prefs.pauseUntilMillis) }
    var showPauseDialog by remember { mutableStateOf(false) }

    var allowRuleCount by remember { mutableIntStateOf(0) }
    var blockRuleCount by remember { mutableIntStateOf(0) }
    var historyCount by remember { mutableIntStateOf(0) }

    fun syncStateFromPrefs() {
        isEnabled = prefs.isEnabled
        isBlockEnabled = prefs.isBlockEnabled
        hasCallScreeningRole = Utils.hasCallScreeningRole(ctx)
        isRepeatedEnabled = prefs.isRepeatedEnabled
        isRegexEnabled = prefs.isRegexEnabled
        pauseUntilMillis = if (prefs.isPauseActive()) prefs.pauseUntilMillis else 0L
        refreshTick++
    }

    LaunchedEffect(refreshTick) {
        val counts = withContext(Dispatchers.IO) {
            val db = AppDatabase.getInstance(ctx)
            val allRules = db.numberRuleDao().selectAll()
            val allows = allRules.count { it.ruleType == NumberRuleType.ALLOW }
            val blocks = allRules.count { it.ruleType == NumberRuleType.BLOCK }
            val logs = db.screeningLogDao().countAll()
            Triple(allows, blocks, logs)
        }
        allowRuleCount = counts.first
        blockRuleCount = counts.second
        historyCount = counts.third
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncStateFromPrefs()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val registerForRepeatedPermissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun requestRepeatedPermissions() =
        registerForRepeatedPermissions.launch(Manifest.permission.READ_CALL_LOG)

    val registerForContactsPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(ctx, blockContactsHint, Toast.LENGTH_LONG).show()
            }
        }

    val roleManager = remember(ctx) { ctx.getSystemService(RoleManager::class.java) }
    val registerForCallScreeningRole =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val granted = Utils.hasCallScreeningRole(ctx)
            hasCallScreeningRole = granted
            if (granted) {
                prefs.isEnabled = true
                isEnabled = true
                Utils.updateMessagesEnabled(ctx)
            } else {
                prefs.isEnabled = false
                isEnabled = false
                Utils.updateMessagesEnabled(ctx)
                Toast.makeText(ctx, roleRequiredToast, Toast.LENGTH_LONG).show()
            }
        }

    fun requestCallScreeningRole() {
        val intent = roleManager?.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        if (intent != null) {
            registerForCallScreeningRole.launch(intent)
        } else {
            Toast.makeText(ctx, roleRequiredToast, Toast.LENGTH_LONG).show()
        }
    }

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    fun activateTemporaryPause(targetMillis: Long) {
        prefs.pauseUntilMillis = targetMillis
        pauseUntilMillis = targetMillis
        showPauseDialog = false
        val formatted = timeFormatter.format(Date(targetMillis))
        Toast.makeText(ctx, ctx.getString(R.string.pause_activated_toast, formatted), Toast.LENGTH_SHORT).show()
        refreshTick++
    }

    val effectiveMode = remember(refreshTick, isEnabled, isBlockEnabled, pauseUntilMillis) {
        ScheduleEvaluator.evaluateNow(prefs)
    }

    val presetCount = remember(refreshTick) { prefs.numberPresets.active().count() }
    val listsSummary = if (allowRuleCount > 0 || blockRuleCount > 0 || presetCount > 0) {
        stringResource(R.string.lists_summary_active, allowRuleCount, blockRuleCount, presetCount)
    } else {
        null
    }
    val historySummary = if (historyCount > 0) {
        stringResource(R.string.history_summary_count, historyCount)
    } else {
        null
    }
    val scheduleSummary = remember(refreshTick) {
        if (prefs.isScheduleEnabled && prefs.scheduleDaysMask != 0) {
            val modeLabel = when (prefs.scheduleMode) {
                ScheduleMode.BLOCK_ALL -> ctx.getString(R.string.schedule_mode_block_all_short)
                ScheduleMode.SCREEN_ONLY -> ctx.getString(R.string.schedule_mode_screen_only_short)
                ScheduleMode.PAUSE -> ctx.getString(R.string.schedule_mode_pause_short)
            }
            ctx.getString(
                R.string.schedule_summary_active,
                ScheduleEvaluator.formatMinutesOfDay(prefs.scheduleStartMinutes),
                ScheduleEvaluator.formatMinutesOfDay(prefs.scheduleEndMinutes),
                modeLabel,
            )
        } else {
            null
        }
    }

    val repeatedSummary = remember(refreshTick, isRepeatedEnabled) {
        if (isRepeatedEnabled) {
            ctx.getString(R.string.summary_repeated_active, prefs.repeatedCount, prefs.repeatedMinutes)
        } else {
            null
        }
    }
    val regexSummary = remember(refreshTick, isRegexEnabled) {
        if (isRegexEnabled) {
            val allowCount = RegexMatcher.parsePatterns(prefs.regexPatternAllow).size
            val blockCount = RegexMatcher.parsePatterns(prefs.regexPatternBlock).size
            if (allowCount > 0 || blockCount > 0) {
                ctx.getString(R.string.summary_regex_active, allowCount, blockCount)
            } else {
                null
            }
        } else {
            null
        }
    }
    val contactedCount = remember(refreshTick) { prefs.contacted.active().count() }
    val groupsCount = remember(refreshTick) { prefs.groups.active().count() }
    val messagesCount = remember(refreshTick) { prefs.messages.active().count() }
    val simCount = remember(refreshTick) {
        prefs.simAllow.active().count() + prefs.simBlock.active().count()
    }
    val extraCount = remember(refreshTick) {
        prefs.extra.active().count() +
            (if (prefs.isBlockAllowStarredContacts) 1 else 0) +
            (if (prefs.isBlockAllowWhitelist) 1 else 0)
    }

    val modules = listOf(
        Module(
            name = R.string.lists_main,
            description = R.string.lists_description,
            summary = listsSummary,
            badgeStyle = PrecisionBadgeStyle.ORANGE_OUTLINED,
            navigation = onNavigateToLists,
        ),
        Module(
            name = R.string.history_main,
            description = R.string.history_description,
            summary = historySummary,
            badgeStyle = PrecisionBadgeStyle.CARBON_SOLID,
            navigation = onNavigateToHistory,
        ),
        Module(
            name = R.string.schedule_main,
            description = R.string.schedule_description,
            summary = scheduleSummary,
            badgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
            navigation = onNavigateToSchedule,
        ),
        Module(
            name = R.string.repeated_main,
            description = R.string.repeated_description,
            summary = repeatedSummary,
            getPreference = { isRepeatedEnabled },
            setPreference = { isChecked ->
                isRepeatedEnabled = isChecked
                prefs.isRepeatedEnabled = isChecked
                if (isChecked) requestRepeatedPermissions()
            },
            navigation = onNavigateToRepeated,
        ),
        Module(
            name = R.string.regex_main,
            description = R.string.regex_description,
            summary = regexSummary,
            getPreference = { isRegexEnabled },
            setPreference = { isChecked ->
                isRegexEnabled = isChecked
                prefs.isRegexEnabled = isChecked
            },
            navigation = onNavigateToRegex,
        ),
        Module(
            name = R.string.contacted_main,
            description = R.string.contacted_description,
            summary = if (contactedCount > 0) stringResource(R.string.summary_rules_count, contactedCount) else null,
            badgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
            navigation = onNavigateToContacted,
        ),
        Module(
            name = R.string.groups_main,
            description = R.string.groups_description,
            summary = if (groupsCount > 0) stringResource(R.string.summary_rules_count, groupsCount) else null,
            badgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
            navigation = onNavigateToGroups,
        ),
        Module(
            name = R.string.messages_main,
            description = R.string.messages_description,
            summary = if (messagesCount > 0) stringResource(R.string.summary_rules_count, messagesCount) else null,
            badgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
            navigation = onNavigateToMessages,
        ),
        *(if (Utils.isSimFeatureEnabled(ctx)) {
            arrayOf(
                Module(
                    name = R.string.sim,
                    description = R.string.sim_description,
                    summary = if (simCount > 0) stringResource(R.string.summary_rules_count, simCount) else null,
                    badgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
                    navigation = onNavigateToSim,
                ),
            )
        } else {
            emptyArray()
        }),
        Module(
            name = R.string.extra,
            description = R.string.extra_description,
            summary = if (extraCount > 0) stringResource(R.string.summary_rules_count, extraCount) else null,
            badgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
            navigation = onNavigateToExtra,
        ),
    )

    val topLedColor = when {
        !isEnabled -> colors.textMuted
        !hasCallScreeningRole || effectiveMode.isBlockAllActive -> colors.danger
        effectiveMode.fromTemporaryPause || !effectiveMode.shouldScreen -> colors.warning
        else -> colors.signalOrange
    }
    val topLedPulsing = isEnabled && hasCallScreeningRole && effectiveMode.shouldScreen

    Scaffold(
        containerColor = colors.chassisBg,
        topBar = {
            PrecisionTopBar(
                title = stringResource(R.string.app_name),
                showLed = true,
                ledColor = topLedColor,
                ledPulsing = topLedPulsing,
                actions = {
                    PrecisionIconButton(
                        onClick = {
                            val nextBlock = !isBlockEnabled
                            isBlockEnabled = nextBlock
                            prefs.isBlockEnabled = nextBlock
                            Toast.makeText(
                                ctx,
                                if (nextBlock) blockEnabledToast else blockDisabledToast,
                                Toast.LENGTH_SHORT,
                            ).show()
                            if (
                                nextBlock &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                                ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                registerForContactsPermission.launch(Manifest.permission.READ_CONTACTS)
                            }
                        },
                        active = isBlockEnabled,
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isBlockEnabled) R.drawable.ic_baseline_do_not_disturb_on_24
                                else R.drawable.ic_baseline_do_not_disturb_off_24
                            ),
                            tint = if (isBlockEnabled) colors.danger else colors.textPrimary,
                            contentDescription = stringResource(R.string.block_main),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    PrecisionIconButton(onClick = onNavigateToSettings) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_baseline_settings_24),
                            tint = colors.textPrimary,
                            contentDescription = stringResource(R.string.settings),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        },
        bottomBar = {
            ToggleableButton(
                isChecked = isEnabled,
                onToggle = { nextEnabled ->
                    if (nextEnabled) {
                        if (Utils.hasCallScreeningRole(ctx)) {
                            hasCallScreeningRole = true
                            prefs.isEnabled = true
                            prefs.pauseUntilMillis = 0L
                            isEnabled = true
                            pauseUntilMillis = 0L
                            Utils.updateMessagesEnabled(ctx)
                        } else {
                            requestCallScreeningRole()
                        }
                    } else {
                        prefs.isEnabled = false
                        prefs.pauseUntilMillis = 0L
                        isEnabled = false
                        pauseUntilMillis = 0L
                        Utils.updateMessagesEnabled(ctx)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(colors.chassisBg),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 12.dp,
                bottom = 14.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "hero_status_module") {
                PrecisionHeroStatusBanner(
                    isEnabled = isEnabled,
                    isBlockEnabled = isBlockEnabled,
                    hasCallScreeningRole = hasCallScreeningRole,
                    effectiveMode = effectiveMode,
                    pauseUntilFormatted = if (pauseUntilMillis > 0L) {
                        timeFormatter.format(Date(pauseUntilMillis))
                    } else {
                        null
                    },
                    onGrantRole = { requestCallScreeningRole() },
                    onDisableBlockMode = {
                        isBlockEnabled = false
                        prefs.isBlockEnabled = false
                        Toast.makeText(ctx, blockDisabledToast, Toast.LENGTH_SHORT).show()
                    },
                    onRequestTempPause = { showPauseDialog = true },
                    onResumeFromPause = {
                        prefs.pauseUntilMillis = 0L
                        pauseUntilMillis = 0L
                        Toast.makeText(ctx, pauseResumedToast, Toast.LENGTH_SHORT).show()
                        refreshTick++
                    },
                )
            }

            itemsIndexed(
                items = modules,
                key = { _, m -> m.name },
            ) { idx, module ->
                PrecisionModuleRowCard(
                    indexNumber = idx + 1,
                    module = module,
                )
            }
        }
    }

    if (showPauseDialog) {
        PrecisionDialog(
            title = stringResource(R.string.pause_dialog_title),
            onDismissRequest = { showPauseDialog = false },
            content = {
                val now = remember { System.currentTimeMillis() }
                val options = listOf(
                    R.string.pause_15m to (now + 15L * 60_000L),
                    R.string.pause_30m to (now + 30L * 60_000L),
                    R.string.pause_1h to (now + 60L * 60_000L),
                    R.string.pause_2h to (now + 120L * 60_000L),
                    R.string.pause_until_morning to ScheduleEvaluator.computeNextMorning8AmMillis(now),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((labelRes, untilMillis) in options) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceRecessed,
                            border = BorderStroke(1.dp, colors.borderHairline),
                            onClick = { activateTemporaryPause(untilMillis) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = timeFormatter.format(Date(untilMillis)),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    color = colors.signalOrange,
                                )
                            }
                        }
                    }
                }
            },
            actions = {
                PrecisionActionButton(
                    text = stringResource(R.string.cancel),
                    onClick = { showPauseDialog = false },
                    style = PrecisionButtonStyle.OUTLINED_NEUTRAL,
                    minHeight = 38.dp,
                )
            },
        )
    }
}

@Composable
private fun PrecisionHeroStatusBanner(
    isEnabled: Boolean,
    isBlockEnabled: Boolean,
    hasCallScreeningRole: Boolean,
    effectiveMode: EffectiveScreeningMode,
    pauseUntilFormatted: String?,
    onGrantRole: () -> Unit,
    onDisableBlockMode: () -> Unit,
    onRequestTempPause: () -> Unit,
    onResumeFromPause: () -> Unit,
) {
    val colors = SilenceThemeTokens.colors

    val ledColor = when {
        isEnabled && !hasCallScreeningRole -> colors.danger
        isEnabled && effectiveMode.fromTemporaryPause -> colors.warning
        isEnabled && effectiveMode.isBlockAllActive -> colors.danger
        isEnabled && !effectiveMode.shouldScreen && effectiveMode.fromSchedule -> colors.warning
        isEnabled -> colors.signalOrange
        else -> colors.textMuted
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            isEnabled && (!hasCallScreeningRole || effectiveMode.isBlockAllActive) -> colors.dangerBorder
            else -> colors.carbonPanelBorder
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "heroBorder",
    )

    val titleText = when {
        isEnabled && !hasCallScreeningRole -> stringResource(R.string.status_role_missing_title)
        isEnabled && effectiveMode.fromTemporaryPause -> stringResource(R.string.status_temp_paused_title)
        isEnabled && effectiveMode.isBlockAllActive && effectiveMode.fromSchedule ->
            stringResource(R.string.status_schedule_block_all_title)
        isEnabled && effectiveMode.isBlockAllActive -> stringResource(R.string.status_block_all_title)
        isEnabled && !effectiveMode.shouldScreen && effectiveMode.fromSchedule ->
            stringResource(R.string.status_schedule_paused_title)
        isEnabled -> stringResource(R.string.status_active_title)
        else -> stringResource(R.string.status_paused_title)
    }

    val subtitleText = when {
        isEnabled && !hasCallScreeningRole -> stringResource(R.string.status_role_missing_subtitle)
        isEnabled && effectiveMode.fromTemporaryPause && pauseUntilFormatted != null ->
            stringResource(R.string.status_temp_paused_subtitle, pauseUntilFormatted)
        isEnabled && effectiveMode.isBlockAllActive -> stringResource(R.string.status_block_all_subtitle)
        isEnabled && !effectiveMode.shouldScreen && effectiveMode.fromSchedule ->
            stringResource(R.string.status_schedule_paused_subtitle)
        isEnabled -> stringResource(R.string.status_active_subtitle)
        else -> stringResource(R.string.status_paused_subtitle)
    }

    val actionPair: Pair<String, () -> Unit>? = when {
        isEnabled && !hasCallScreeningRole -> stringResource(R.string.status_role_grant) to onGrantRole
        isEnabled && effectiveMode.fromTemporaryPause -> stringResource(R.string.status_resume_now) to onResumeFromPause
        isEnabled && isBlockEnabled -> stringResource(R.string.status_block_all_turn_off) to onDisableBlockMode
        isEnabled -> stringResource(R.string.status_pause_button) to onRequestTempPause
        else -> null
    }

    val gridLineColor = colors.carbonGridLine

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.carbonPanel,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Subtle Braun industrial technical grid on the right third of the carbon module
                    val strokePx = 1.dp.toPx()
                    val x1 = size.width * 0.72f
                    val x2 = size.width * 0.86f
                    val yMid = size.height * 0.5f
                    drawLine(gridLineColor, Offset(x1, 0f), Offset(x1, size.height), strokeWidth = strokePx)
                    drawLine(gridLineColor, Offset(x2, 0f), Offset(x2, size.height), strokeWidth = strokePx)
                    drawLine(gridLineColor, Offset(x1, yMid), Offset(size.width, yMid), strokeWidth = strokePx)
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrecisionStatusLed(
                    color = ledColor,
                    coreSize = 10.dp,
                    haloSize = 22.dp,
                    pulsing = isEnabled && hasCallScreeningRole && effectiveMode.shouldScreen,
                )
                Spacer(modifier = Modifier.width(10.dp))
                AnimatedContent(
                    targetState = titleText to subtitleText,
                    transitionSpec = {
                        fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                    },
                    modifier = Modifier.weight(1f),
                    label = "heroStatusText",
                ) { (t, s) ->
                    Column {
                        Text(
                            text = t,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.textOnCarbon,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = s,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 15.5.sp,
                            ),
                            color = colors.textOnCarbonMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                if (actionPair != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.carbonPanelElevated,
                        border = BorderStroke(1.dp, colors.carbonPanelBorder),
                        onClick = actionPair.second,
                    ) {
                        Text(
                            text = actionPair.first,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.textOnCarbon,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrecisionModuleRowCard(
    indexNumber: Int,
    module: Module,
) {
    val colors = SilenceThemeTokens.colors
    val hasSwitch = module.getPreference != null && module.setPreference != null
    val title = stringResource(module.name)
    val baseDescription = stringResource(module.description).trimEnd('。', '.')
    val combinedDescription = if (hasSwitch && !module.summary.isNullOrBlank()) {
        "$baseDescription · ${module.summary}"
    } else {
        baseDescription
    }

    PrecisionCard(
        onClick = module.navigation,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = String.format(Locale.US, "%02d", indexNumber),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                ),
                color = colors.textMuted,
                modifier = Modifier
                    .width(28.dp)
                    .align(Alignment.Top)
                    .padding(top = 2.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = combinedDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            when {
                hasSwitch -> {
                    val checked = module.getPreference!!.invoke()
                    PrecisionHardwareSwitch(
                        checked = checked,
                        onCheckedChange = { next -> module.setPreference!!.invoke(next) },
                    )
                }
                !module.summary.isNullOrBlank() -> {
                    PrecisionBadge(
                        text = module.summary,
                        style = module.badgeStyle,
                    )
                }
                else -> {
                    PrecisionChevron()
                }
            }
        }
    }
}

@Preview
@Composable
fun ModuleScreenPreview() {
    SilenceTheme {
        val navController = rememberNavController()
        MainScreen(
            ctx = LocalContext.current,
            prefs = Preferences(LocalContext.current),
            onNavigateToLists = { navController.navigate(Route.LISTS) },
            onNavigateToHistory = { navController.navigate(Route.HISTORY) },
            onNavigateToSchedule = { navController.navigate(Route.SCHEDULE) },
            onNavigateToContacted = { navController.navigate(Route.CONTACTED) },
            onNavigateToGroups = { navController.navigate(Route.GROUPS) },
            onNavigateToRepeated = { navController.navigate(Route.REPEATED) },
            onNavigateToMessages = { navController.navigate(Route.MESSAGES) },
            onNavigateToSim = { navController.navigate(Route.SIM) },
            onNavigateToExtra = { navController.navigate(Route.EXTRA) },
            onNavigateToSettings = { navController.navigate(Route.SETTINGS) },
            onNavigateToRegex = { navController.navigate(Route.REGEX) },
        )
    }
}
