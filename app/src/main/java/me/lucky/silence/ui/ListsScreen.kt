package me.lucky.silence.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.lucky.silence.AppDatabase
import me.lucky.silence.NumberMatchMode
import me.lucky.silence.NumberPreset
import me.lucky.silence.NumberRule
import me.lucky.silence.NumberRuleType
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.screening.NumberRuleMatcher
import me.lucky.silence.ui.common.Preference
import me.lucky.silence.ui.common.PreferenceList
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionActionButton
import me.lucky.silence.ui.theme.PrecisionBadge
import me.lucky.silence.ui.theme.PrecisionBadgeStyle
import me.lucky.silence.ui.theme.PrecisionButtonStyle
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionCompactChip
import me.lucky.silence.ui.theme.PrecisionDialog
import me.lucky.silence.ui.theme.PrecisionSegmentedTabs
import me.lucky.silence.ui.theme.PrecisionTextField
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun ListsScreen(ctx: Context, prefs: Preferences, onBackPressed: () -> Boolean) {
    val colors = SilenceThemeTokens.colors
    val scope = rememberCoroutineScope()
    val dao = remember(ctx) { AppDatabase.getInstance(ctx).numberRuleDao() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var allRules by remember { mutableStateOf<List<NumberRule>>(emptyList()) }
    var showAddDialog by remember { mutableStateOf(false) }

    var dialogPattern by remember { mutableStateOf("") }
    var dialogLabel by remember { mutableStateOf("") }
    var dialogMatchMode by remember { mutableStateOf(NumberMatchMode.EXACT) }
    var dialogError by remember { mutableStateOf(false) }

    val addedToast = stringResource(R.string.lists_rule_added)
    val deletedToast = stringResource(R.string.lists_rule_deleted)
    val pickFailedToast = stringResource(R.string.lists_contact_pick_failed)

    fun reloadRules() {
        scope.launch {
            allRules = withContext(Dispatchers.IO) { dao.selectAll() }
        }
    }

    LaunchedEffect(Unit) {
        reloadRules()
    }

    val contactPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                try {
                    ctx.contentResolver.query(
                        uri,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                            val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                            num to name
                        } else {
                            null
                        }
                    }
                } catch (_: Throwable) {
                    null
                }
            }
            if (picked != null && picked.first.isNotBlank()) {
                dialogPattern = NumberRuleMatcher.normalizePattern(picked.first)
                if (dialogLabel.isBlank() && picked.second.isNotBlank()) {
                    dialogLabel = picked.second.trim()
                }
                dialogError = false
            } else {
                Toast.makeText(ctx, pickFailedToast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val activeType = if (selectedTab == 0) NumberRuleType.ALLOW else NumberRuleType.BLOCK
    val visibleRules = remember(allRules, selectedTab, searchQuery) {
        if (selectedTab == 2) {
            emptyList()
        } else {
            val query = searchQuery.trim().lowercase()
            allRules.filter { rule ->
                rule.ruleType == activeType && (
                    query.isEmpty() ||
                        rule.pattern.lowercase().contains(query) ||
                        rule.label.lowercase().contains(query)
                )
            }
        }
    }

    Screen(
        title = R.string.lists_main,
        onBackPressed = onBackPressed,
        scrollable = false,
        floatingActionButton = {
            if (selectedTab != 2) {
                PrecisionActionButton(
                    text = "+ ${stringResource(R.string.lists_add_rule)}",
                    onClick = {
                        dialogPattern = ""
                        dialogLabel = ""
                        dialogMatchMode = NumberMatchMode.EXACT
                        dialogError = false
                        showAddDialog = true
                    },
                    style = PrecisionButtonStyle.CARBON_PRIMARY,
                    minHeight = 48.dp,
                    leadingDotColor = colors.signalOrange,
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        },
    ) {
        PrecisionSegmentedTabs(
            tabs = listOf(
                stringResource(R.string.lists_tab_allow),
                stringResource(R.string.lists_tab_block),
                stringResource(R.string.lists_tab_presets),
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
        )

        if (selectedTab == 2) {
            PresetsTabContent(prefs = prefs)
        } else {
            if (allRules.any { it.ruleType == activeType }) {
                PrecisionTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = stringResource(R.string.lists_search_hint),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                )
            }
            if (visibleRules.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    PrecisionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(
                                    if (selectedTab == 0) R.string.lists_empty_allow
                                    else R.string.lists_empty_block
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 6.dp,
                        bottom = 92.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items = visibleRules, key = { it.uid }) { rule ->
                        RuleItemCard(
                            rule = rule,
                            onDelete = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { dao.deleteById(rule.uid) }
                                    allRules = withContext(Dispatchers.IO) { dao.selectAll() }
                                    Toast.makeText(ctx, deletedToast, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        PrecisionDialog(
            title = stringResource(
                if (activeType == NumberRuleType.ALLOW) R.string.lists_add_allow_title
                else R.string.lists_add_block_title
            ),
            onDismissRequest = { showAddDialog = false },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrecisionTextField(
                        value = dialogPattern,
                        onValueChange = {
                            dialogPattern = it
                            dialogError = false
                        },
                        label = stringResource(R.string.lists_number_hint),
                        supportingText = if (dialogError) stringResource(R.string.lists_invalid_number) else null,
                        isError = dialogError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrecisionCompactChip(
                            text = stringResource(R.string.lists_match_exact),
                            selected = dialogMatchMode == NumberMatchMode.EXACT,
                            onClick = { dialogMatchMode = NumberMatchMode.EXACT },
                            modifier = Modifier.weight(1f),
                        )
                        PrecisionCompactChip(
                            text = stringResource(R.string.lists_match_prefix),
                            selected = dialogMatchMode == NumberMatchMode.PREFIX,
                            onClick = { dialogMatchMode = NumberMatchMode.PREFIX },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    PrecisionTextField(
                        value = dialogLabel,
                        onValueChange = { dialogLabel = it.take(64) },
                        label = stringResource(R.string.lists_label_hint),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrecisionActionButton(
                        text = stringResource(R.string.lists_pick_contact),
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_PICK,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            )
                            try {
                                contactPicker.launch(intent)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(ctx, pickFailedToast, Toast.LENGTH_SHORT).show()
                            }
                        },
                        style = PrecisionButtonStyle.OUTLINED_NEUTRAL,
                        minHeight = 40.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            actions = {
                PrecisionActionButton(
                    text = stringResource(R.string.cancel),
                    onClick = { showAddDialog = false },
                    style = PrecisionButtonStyle.OUTLINED_NEUTRAL,
                    minHeight = 38.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                PrecisionActionButton(
                    text = stringResource(R.string.save),
                    onClick = {
                        val normalized = NumberRuleMatcher.normalizePattern(dialogPattern)
                        if (normalized.isEmpty()) {
                            dialogError = true
                            return@PrecisionActionButton
                        }
                        val rule = NumberRule(
                            pattern = normalized,
                            ruleType = activeType,
                            matchMode = dialogMatchMode,
                            label = dialogLabel.trim(),
                            createdAt = System.currentTimeMillis(),
                        )
                        showAddDialog = false
                        scope.launch {
                            withContext(Dispatchers.IO) { dao.upsert(rule) }
                            allRules = withContext(Dispatchers.IO) { dao.selectAll() }
                            Toast.makeText(ctx, addedToast, Toast.LENGTH_SHORT).show()
                        }
                    },
                    style = PrecisionButtonStyle.ORANGE_ACCENT,
                    minHeight = 38.dp,
                )
            },
        )
    }
}

@Composable
private fun PresetsTabContent(prefs: Preferences) {
    val colors = SilenceThemeTokens.colors
    val presetPreferences = listOf(
        Preference(
            getValue = { prefs.numberPresets.has(NumberPreset.BLOCK_95_LONG) },
            setValue = { prefs.setNumberPreset(NumberPreset.BLOCK_95_LONG, it) },
            name = R.string.preset_95_long,
            description = R.string.preset_95_long_description,
        ),
        Preference(
            getValue = { prefs.numberPresets.has(NumberPreset.BLOCK_400_800) },
            setValue = { prefs.setNumberPreset(NumberPreset.BLOCK_400_800, it) },
            name = R.string.preset_400_800,
            description = R.string.preset_400_800_description,
        ),
        Preference(
            getValue = { prefs.numberPresets.has(NumberPreset.BLOCK_VIRTUAL_CARRIER) },
            setValue = { prefs.setNumberPreset(NumberPreset.BLOCK_VIRTUAL_CARRIER, it) },
            name = R.string.preset_virtual_carrier,
            description = R.string.preset_virtual_carrier_description,
        ),
        Preference(
            getValue = { prefs.numberPresets.has(NumberPreset.BLOCK_OVERSEAS) },
            setValue = { prefs.setNumberPreset(NumberPreset.BLOCK_OVERSEAS, it) },
            name = R.string.preset_overseas,
            description = R.string.preset_overseas_description,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        PreferenceList(presetPreferences)
        PrecisionCard(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            containerColor = colors.surfaceRecessed,
        ) {
            Text(
                text = stringResource(R.string.preset_priority_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(14.dp),
            )
        }
        Spacer(modifier = Modifier.height(20.dp).navigationBarsPadding())
    }
}

@Composable
private fun RuleItemCard(
    rule: NumberRule,
    onDelete: () -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    val badgeStyle = if (rule.ruleType == NumberRuleType.ALLOW) {
        PrecisionBadgeStyle.SUCCESS_OUTLINED
    } else {
        PrecisionBadgeStyle.DANGER_OUTLINED
    }
    PrecisionCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = rule.pattern,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = colors.textPrimary,
                    )
                    PrecisionBadge(
                        text = stringResource(
                            if (rule.matchMode == NumberMatchMode.PREFIX) R.string.lists_badge_prefix
                            else R.string.lists_badge_exact
                        ),
                        style = badgeStyle,
                    )
                }
                if (rule.label.isNotBlank()) {
                    Text(
                        text = rule.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            PrecisionCompactChip(
                text = stringResource(R.string.delete),
                onClick = onDelete,
                danger = true,
            )
        }
    }
}
