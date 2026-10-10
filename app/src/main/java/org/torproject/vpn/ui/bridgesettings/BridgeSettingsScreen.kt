package org.torproject.vpn.ui.bridgesettings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import org.torproject.vpn.R
import org.torproject.vpn.ui.bridgesettings.model.BridgeSettingsViewModel
import org.torproject.vpn.ui.composable.TopAppBar
import org.torproject.vpn.ui.preview.ThemePreviewProvider
import org.torproject.vpn.utils.GetAppDrawable
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType
import org.torproject.vpn.utils.bridgeType
import org.torproject.vpn.utils.getBridgeTypeLabelRes

@Composable
fun BridgeSettingsScreen(
    state: BridgeSettingsViewModel.State,
    onEvent: (BridgeSettingsViewModel.Event) -> Unit = {},
    onNavigateUp: () -> Unit = {},
    onNavigateToBridgeBot: () -> Unit = {},
    onNavigateToBridgeLines: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val bridgesAddedMessage = stringResource(R.string.bridges_added)
    val actionConnectText = stringResource(R.string.action_connect)

    LaunchedEffect(state.showBridgesAddedSnackbar) {
        if (state.showBridgesAddedSnackbar) {
            val result = snackbarHostState.showSnackbar(
                message = bridgesAddedMessage,
                actionLabel = actionConnectText
            )
            if (result == SnackbarResult.ActionPerformed) {
                onEvent(BridgeSettingsViewModel.Event.StartVpn)
            }
            onEvent(BridgeSettingsViewModel.Event.ResetBridgesAddedSnackbar)
        }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = stringResource(R.string.bridges),
                scrollBehavior = scrollBehavior,
                onNavigateUp = onNavigateUp
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.use_a_bridge_info),
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = stringResource(R.string.bridge_options),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 0.dp),
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary
            )

            // No bridge
            BridgeOptionItem(
                title = stringResource(R.string.bridge_option_no_bridge),
                subtitle = stringResource(R.string.bridge_option_no_bridge_description),
                selected = state.bridgeType == BridgeType.None,
                onClick = {
                    onEvent(BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.None))
                },
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // obfs4
            BridgeOptionItem(
                title = stringResource(R.string.obfs4_built_in),
                subtitle = stringResource(R.string.obfs4_description),
                selected = state.bridgeType == BridgeType.Obfs4,
                onClick = {
                    onEvent(BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Obfs4))
                },
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // Snowflake
            BridgeOptionItem(
                title = stringResource(R.string.snowflake),
                subtitle = stringResource(R.string.snowflake_description),
                selected = state.bridgeType == BridgeType.Snowflake,
                onClick = {
                    onEvent(BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Snowflake))
                },
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // Manual / Added by you
            if (state.isManualOptionVisible) {
                val manualSubtitle = if (state.bridgeLines.isEmpty()) {
                    stringResource(R.string.action_paste_bridges)
                } else {
                    val uniqueTypes = state.bridgeLines.mapNotNull { it.bridgeType() }.toSet()
                    if (uniqueTypes.size > 1) {
                        pluralStringResource(
                            R.plurals.n_bridges,
                            state.bridgeLines.size,
                            state.bridgeLines.size
                        )
                    } else {
                        val typeLabel =
                            uniqueTypes.firstOrNull()?.let {
                                getBridgeTypeLabelRes(it)?.let { res -> stringResource(res) }
                            }
                                ?: ""
                        pluralStringResource(
                            R.plurals.n_bridges,
                            state.bridgeLines.size,
                            "${state.bridgeLines.size} $typeLabel".trim()
                        )
                    }
                }
                BridgeOptionItem(
                    title = stringResource(R.string.added_by_you),
                    subtitle = manualSubtitle,
                    selected = state.bridgeType == BridgeType.Manual,
                    showEditIcon = true,
                    onClick = {
                        onEvent(BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Manual))
                    },
                    onEditClick = onNavigateToBridgeLines
                )
            }

            // Add new bridge entry
            if (state.isAddBridgeEntryVisible) {
                BridgeOptionItem(
                    title = stringResource(R.string.add_new_bridge),
                    subtitle = stringResource(R.string.bridge_address_description),
                    leadingIcon = painterResource(R.drawable.plus),
                    onClick = onNavigateToBridgeLines
                )
            }

            Text(
                text = stringResource(R.string.get_new_bridges),

                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(16.dp),
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = stringResource(R.string.get_new_bridges_description),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium
            )

            EntryCardItem(
                title = stringResource(R.string.bridge_bot),
                subtitle = stringResource(R.string.ask_bridge_bot),
                leadingIcon = painterResource(R.drawable.bridge_bot_icon),
                isExternal = false,
                onClick = onNavigateToBridgeBot
            )

            state.appDrawables.forEach { (appType, drawable) ->
                val title = when (appType) {
                    GetAppDrawable.AppType.Email -> stringResource(R.string.email_providers)
                    GetAppDrawable.AppType.WebBrowser -> stringResource(R.string.web)
                    GetAppDrawable.AppType.Telegram -> stringResource(R.string.telegram)
                }
                val subtitle = when (appType) {
                    GetAppDrawable.AppType.Email -> "bridges@torproject.org"
                    GetAppDrawable.AppType.WebBrowser -> "bridges.torproject.org"
                    GetAppDrawable.AppType.Telegram -> stringResource(
                        R.string.telegram_bot_subtitle,
                        "@GetBridgesBot"
                    )
                }
                val event = when (appType) {
                    GetAppDrawable.AppType.Email -> BridgeSettingsViewModel.Event.OpenEmailBot
                    GetAppDrawable.AppType.WebBrowser -> BridgeSettingsViewModel.Event.OpenWebBot
                    GetAppDrawable.AppType.Telegram -> BridgeSettingsViewModel.Event.OpenTelegramBot
                }
                val painter = remember(drawable) {
                    drawable?.toBitmap(96, 96)?.asImageBitmap()?.let { BitmapPainter(it) }
                }

                EntryCardItem(
                    title = title,
                    subtitle = subtitle,
                    leadingIcon = painter,
                    isExternal = true,
                    onClick = { onEvent(event) }
                )
            }
            Spacer(modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
private fun BridgeOptionItem(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    selected: Boolean = false,
    leadingIcon: Painter? = null,
    showEditIcon: Boolean = false,
    onClick: () -> Unit,
    onEditClick: () -> Unit = {}
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        painter = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(24.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                } else {
                    RadioButton(
                        selected = selected,
                        onClick = onClick
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showEditIcon) {
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .width(2.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
                )
                IconButton(onClick = onEditClick) {
                    Icon(
                        painter = painterResource(R.drawable.pencil),
                        contentDescription = "Edit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryCardItem(
    title: String,
    subtitle: String,
    leadingIcon: Painter? = null,
    isExternal: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        painter = leadingIcon,
                        contentDescription = null,
                        tint = Color.Unspecified
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            )
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,

                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = subtitle,

                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (isExternal) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up_right),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeSettingsInitialScreenPreview() {
    BridgeSettingsScreen(
        state = BridgeSettingsViewModel.State(
            bridgeType = BridgeType.None
        )
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeSettingsObfs4ScreenPreview() {
    BridgeSettingsScreen(
        state = BridgeSettingsViewModel.State(
            bridgeType = BridgeType.Obfs4
        )
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeSettingsManualScreenPreview() {
    BridgeSettingsScreen(
        state = BridgeSettingsViewModel.State(
            bridgeType = BridgeType.Manual,
            bridgeLines = listOf(
                "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345678 cert=abc iat-mode=0",
                "obfs4 192.0.2.2:443 1234567890abcdef1234567890abcdef12345679 cert=xyz iat-mode=0"
            )
        )
    )
}
