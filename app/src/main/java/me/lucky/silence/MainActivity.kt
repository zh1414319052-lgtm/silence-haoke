package me.lucky.silence

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import me.lucky.silence.ui.App
import me.lucky.silence.ui.common.Route
import me.lucky.silence.ui.theme.SilenceTheme
import me.lucky.silence.updates.HaokeUpdateModels
import me.lucky.silence.updates.HaokeUpdateRuntime
import me.lucky.silence.updates.UpdateAvailableDialog

open class MainActivity : ComponentActivity() {
    private var appliedLocaleTag: String? = null
    protected open val enableHaokeAutoUpdates: Boolean = true

    private var updateRuntime: HaokeUpdateRuntime? = null
    private var isInForeground = false
    private var currentRoute: String = Route.MODULES

    private var pendingUpdateOffer by mutableStateOf<HaokeUpdateModels.Release?>(null)
    private var isCheckingUpdates by mutableStateOf(false)
    private var manualUpdateStatus by mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        val wrapped = AppLocaleManager.wrapContext(newBase)
        appliedLocaleTag = AppLocaleManager.currentSystemTargetTag(newBase)
        super.attachBaseContext(wrapped)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = Preferences(this)
        prefs.runMigrationIfNeeded()
        NotificationManager(this).createNotificationChannels()

        if (enableHaokeAutoUpdates) {
            updateRuntime = HaokeUpdateRuntime(
                this,
                object : HaokeUpdateRuntime.UiCallbacks {
                    override fun canPresentOfferNow(): Boolean =
                        isInForeground && !isFinishing && !isDestroyed &&
                            (currentRoute == Route.MODULES || currentRoute == Route.SETTINGS)

                    override fun showUpdateOffer(
                        release: HaokeUpdateModels.Release,
                        runtime: HaokeUpdateRuntime,
                    ) {
                        isCheckingUpdates = false
                        manualUpdateStatus = null
                        pendingUpdateOffer = release
                    }

                    override fun showManualStatus(
                        kind: HaokeUpdateModels.ResultKind,
                        errorCode: String?,
                    ) {
                        isCheckingUpdates = false
                        val message = when (kind) {
                            HaokeUpdateModels.ResultKind.CURRENT ->
                                getString(R.string.update_status_current, BuildConfig.VERSION_NAME)
                            HaokeUpdateModels.ResultKind.NONE,
                            HaokeUpdateModels.ResultKind.WITHDRAWN ->
                                getString(R.string.update_status_none)
                            HaokeUpdateModels.ResultKind.INCOMPATIBLE ->
                                getString(R.string.update_status_incompatible)
                            else ->
                                getString(R.string.update_status_unavailable)
                        }
                        manualUpdateStatus = message
                        Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                    }

                    override fun openExternalUrl(url: String) {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        try {
                            startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                this@MainActivity,
                                R.string.browser_open_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                },
            )
        }

        setContent {
            val darkTheme = isSystemInDarkTheme()
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            SilenceTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                App(
                    ctx = this,
                    navController = navController,
                    onRouteChanged = { route ->
                        currentRoute = route
                        syncUpdateLifecycle()
                    },
                    isCheckingUpdates = isCheckingUpdates,
                    manualUpdateStatus = manualUpdateStatus,
                    onCheckUpdatesManual = {
                        val rt = updateRuntime
                        if (rt != null) {
                            isCheckingUpdates = true
                            manualUpdateStatus = getString(R.string.update_status_checking)
                            rt.checkManual()
                        }
                    },
                )

                val offer = pendingUpdateOffer
                if (offer != null) {
                    UpdateAvailableDialog(
                        release = offer,
                        onOpenVersionPage = {
                            updateRuntime?.onUserOpenVersionPage()
                        },
                        onLater = {
                            updateRuntime?.onUserLater()
                            pendingUpdateOffer = null
                        },
                        onIgnore = {
                            updateRuntime?.onUserIgnore()
                            pendingUpdateOffer = null
                        },
                        onDismiss = {
                            updateRuntime?.onOfferDismissed()
                            pendingUpdateOffer = null
                        },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isInForeground = true
        syncUpdateLifecycle()
    }

    override fun onResume() {
        super.onResume()
        val currentTag = AppLocaleManager.currentSystemTargetTag(this)
        if (appliedLocaleTag != null && appliedLocaleTag != currentTag) {
            NotificationManager(this).createNotificationChannels()
            recreate()
        }
    }

    override fun onStop() {
        isInForeground = false
        updateRuntime?.updateLifecycle(false, false)
        super.onStop()
    }

    override fun onDestroy() {
        updateRuntime?.dispose()
        updateRuntime = null
        super.onDestroy()
    }

    private fun syncUpdateLifecycle() {
        if (!enableHaokeAutoUpdates) return
        val canAutoPrompt = isInForeground && currentRoute == Route.MODULES
        updateRuntime?.updateLifecycle(isInForeground, canAutoPrompt)
    }
}
