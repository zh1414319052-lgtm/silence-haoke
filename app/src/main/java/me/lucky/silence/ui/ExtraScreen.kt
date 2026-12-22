package me.lucky.silence.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import me.lucky.silence.Extra
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.ui.common.Preference
import me.lucky.silence.ui.common.PreferenceList
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionSectionHeader
import me.lucky.silence.ui.theme.SilenceTheme

@Composable
fun ExtraScreen(prefs: Preferences, onBackPressed: () -> Boolean) {
    val ctx = LocalContext.current
    val contactsState = remember { mutableStateOf(prefs.extra.has(Extra.CONTACTS)) }
    val starredBypassState = remember { mutableStateOf(prefs.isBlockAllowStarredContacts) }
    val whitelistBypassState = remember { mutableStateOf(prefs.isBlockAllowWhitelist) }

    val deniedAllowMsg = stringResource(R.string.contacts_permission_denied_allow)
    val deniedBlockMsg = stringResource(R.string.contacts_permission_denied_block)
    val starredDeniedMsg = stringResource(R.string.starred_permission_denied)

    val registerForContactsPermissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (!isGranted) {
                val msg = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    deniedAllowMsg
                } else {
                    deniedBlockMsg
                }
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            }
        }

    val registerForStarredPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (!isGranted) {
                Toast.makeText(ctx, starredDeniedMsg, Toast.LENGTH_LONG).show()
            }
        }

    fun requestContactsPermissionsIfMissing() {
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            registerForContactsPermissions.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    fun requestStarredPermissionIfMissing() {
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            registerForStarredPermission.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    val generalPreferences = listOf(
        Preference(
            getValue = { contactsState.value },
            setValue = { isChecked ->
                contactsState.value = isChecked
                prefs.setExtra(Extra.CONTACTS, isChecked)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    if (isChecked) requestContactsPermissionsIfMissing()
                } else {
                    if (!isChecked) requestContactsPermissionsIfMissing()
                }
            },
            name = R.string.extra_contacts,
            description = R.string.extra_contacts_description,
            state = contactsState,
        ),
        Preference(
            getValue = { prefs.extra.has(Extra.SHORT_NUMBERS) },
            setValue = { isChecked -> prefs.setExtra(Extra.SHORT_NUMBERS, isChecked) },
            name = R.string.extra_short_numbers,
            description = R.string.extra_short_numbers_description,
        ),
        Preference(
            getValue = { prefs.extra.has(Extra.UNKNOWN_NUMBERS) },
            setValue = { isChecked -> prefs.setExtra(Extra.UNKNOWN_NUMBERS, isChecked) },
            name = R.string.extra_unknown_numbers,
            description = R.string.extra_unknown_numbers_description,
        ),
        Preference(
            getValue = { prefs.extra.has(Extra.NOT_PLUS_NUMBERS) },
            setValue = { isChecked -> prefs.setExtra(Extra.NOT_PLUS_NUMBERS, isChecked) },
            name = R.string.extra_plus_numbers,
            description = R.string.extra_plus_numbers_description,
        ),
        *(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            arrayOf(
                Preference(
                    getValue = { prefs.extra.has(Extra.STIR) },
                    setValue = { isChecked -> prefs.setExtra(Extra.STIR, isChecked) },
                    name = R.string.extra_stir,
                    description = R.string.extra_stir_description,
                )
            )
        } else {
            emptyArray()
        }),
    )

    val blockAllExceptions = listOf(
        Preference(
            getValue = { starredBypassState.value },
            setValue = { isChecked ->
                starredBypassState.value = isChecked
                prefs.isBlockAllowStarredContacts = isChecked
                if (isChecked) requestStarredPermissionIfMissing()
            },
            name = R.string.extra_block_allow_starred,
            description = R.string.extra_block_allow_starred_description,
            state = starredBypassState,
        ),
        Preference(
            getValue = { whitelistBypassState.value },
            setValue = { isChecked ->
                whitelistBypassState.value = isChecked
                prefs.isBlockAllowWhitelist = isChecked
            },
            name = R.string.extra_block_allow_whitelist,
            description = R.string.extra_block_allow_whitelist_description,
            state = whitelistBypassState,
        ),
    )

    Screen(title = R.string.extra, onBackPressed = onBackPressed) {
        PrecisionSectionHeader(
            text = stringResource(R.string.extra_section_general),
            indexPrefix = "01",
        )
        PreferenceList(generalPreferences)

        PrecisionSectionHeader(
            text = stringResource(R.string.extra_section_block_exceptions),
            indexPrefix = "02",
        )
        PreferenceList(blockAllExceptions)
    }
}

@Preview
@Composable
fun ExtraScreenPreview() {
    SilenceTheme {
        ExtraScreen(Preferences(LocalContext.current)) { true }
    }
}
