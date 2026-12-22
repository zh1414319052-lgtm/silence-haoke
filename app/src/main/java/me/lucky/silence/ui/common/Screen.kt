package me.lucky.silence.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.lucky.silence.ui.theme.PrecisionTopBar
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun Screen(
    title: Int,
    onBackPressed: () -> Boolean,
    scrollable: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    Scaffold(
        containerColor = colors.chassisBg,
        topBar = {
            PrecisionTopBar(
                title = stringResource(title),
                onBackPressed = { onBackPressed() },
                actions = actions,
            )
        },
        floatingActionButton = floatingActionButton,
    ) { padding ->
        val modifier = if (scrollable) {
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(colors.chassisBg)
                .verticalScroll(rememberScrollState())
        } else {
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(colors.chassisBg)
        }
        Column(modifier = modifier) {
            content()
            if (scrollable) {
                Spacer(modifier = Modifier.height(20.dp).navigationBarsPadding())
            }
        }
    }
}
