package org.torproject.vpn.ui.approuting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.torproject.vpn.R
import org.torproject.vpn.ui.approuting.menu.AppRoutingMenu
import org.torproject.vpn.ui.approuting.menu.MenuItem
import org.torproject.vpn.ui.approuting.model.AppRoutingViewModel
import org.torproject.vpn.ui.composable.AppListItem
import org.torproject.vpn.ui.composable.CategoryHeader
import org.torproject.vpn.ui.composable.TopAppBar
import org.torproject.vpn.ui.composable.TorListItem
import org.torproject.vpn.ui.preview.ThemePreviewProvider
import org.torproject.vpn.ui.theme.spacingSizeUltraSmall
import org.torproject.vpn.vpn.ConnectionState
import org.torproject.vpn.vpn.VpnStatusObservable
import kotlin.random.Random

@Composable
fun AppRoutingScreen(
    onNavigateUp: () -> Unit,
    onNavigateToAppDetail: (packageName: String) -> Unit,
    viewModel: AppRoutingViewModel = viewModel()
) {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val torPoweredApps by viewModel.torPoweredApps.collectAsStateWithLifecycle()
    val protectedApps by viewModel.protectedApps.collectAsStateWithLifecycle()
    val isProtectAllAppsEnabled by viewModel.isProtectAllAppsEnabled.collectAsStateWithLifecycle()
    val connectionState by VpnStatusObservable.statusLiveData.collectAsStateWithLifecycle()

    ScreenContent(
        apps = apps,
        torPoweredApps = torPoweredApps,
        protectedApps = protectedApps,
        isProtectAllAppsEnabled = isProtectAllAppsEnabled,
        onProtectAllAppsToggled = { enabled -> viewModel.protectAllApps(enabled) },
        onNavigateUp = onNavigateUp,
        onNavigateToAppDetail = onNavigateToAppDetail,
        isVPNActive = connectionState == ConnectionState.CONNECTED,
        onRefreshCircuits = { viewModel.refreshCircuits() },
        onLoadLabel = { packageName -> viewModel.getLabel(packageName) },
        onUpdateRoutingStatus = { packageName, enabled ->
            viewModel.updateRouting(packageName, enabled)
        }
    )
}

@Composable
fun ScreenContent(
    apps: Set<String> = emptySet(),
    torPoweredApps: Set<String> = emptySet(),
    protectedApps: Set<String> = emptySet(),
    isVPNActive: Boolean = false,
    isProtectAllAppsEnabled: Boolean = false,
    onProtectAllAppsToggled: (enabled: Boolean) -> Unit = {},
    onRefreshCircuits: () -> Unit = {},
    onLoadLabel: (packageName: String) -> String = { "" },
    onUpdateRoutingStatus: (packageName: String, enabled: Boolean) -> Unit = { _, _ -> },
    onNavigateUp: () -> Unit = {},
    onNavigateToAppDetail: (packageName: String) -> Unit = {}
) {
    var shouldShowRefreshDialog by rememberSaveable { mutableStateOf(false) }

    if (shouldShowRefreshDialog) {
        RefreshDialog(
            onDismiss = { shouldShowRefreshDialog = false },
            onConfirm = onRefreshCircuits
        )
    }

    @Composable
    fun Menu() {
        AppRoutingMenu(isVPNActive = isVPNActive) { menuItem ->
            when (menuItem) {
                MenuItem.REFRESH_CIRCUITS -> {
                    shouldShowRefreshDialog = true
                }
            }
        }
    }

    @Composable
    fun ProtectHeader() {
        Card(
            modifier = Modifier.padding(dimensionResource(R.dimen.default_padding)),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = dimensionResource(R.dimen.super_toggle_padding),
                        vertical = dimensionResource(R.dimen.compact_padding)
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.action_protect_all_apps),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Switch(
                    checked = isProtectAllAppsEnabled,
                    onCheckedChange = onProtectAllAppsToggled
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.apps),
                onNavigateUp = onNavigateUp,
                actions = { Menu() }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding()),
            contentPadding = PaddingValues(
                bottom = paddingValues.calculateBottomPadding()
            )
        ) {
            item(key = "ProtectHeader") {
                ProtectHeader()
            }

            item(key = "tor.apps") {
                CategoryHeader(category = stringResource(R.string.app_routing_tor_apps))

                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = dimensionResource(R.dimen.default_padding),
                            vertical = dimensionResource(R.dimen.compact_padding)
                        ),
                    horizontalArrangement = Arrangement.spacedBy(spacingSizeUltraSmall)
                ) {
                    items(items = torPoweredApps.toList(), key = { it }) { packageName ->
                        TorListItem(
                            appName = onLoadLabel(packageName),
                            packageName = packageName,
                            onClick = { onNavigateToAppDetail(packageName) }
                        )
                    }
                }
            }

            items(items = apps.toList(), key = { it }) { packageName ->
                AppListItem(
                    appName = onLoadLabel(packageName),
                    packageName = packageName,
                    isRoutingEnabled = protectedApps.contains(packageName),
                    onRoutingToggled = { enabled -> onUpdateRoutingStatus(packageName, enabled) },
                    onClick = { onNavigateToAppDetail(packageName) }
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppRoutingScreenPreviewPartialProtected() {
    ScreenContent(
        apps = (4..15).map { "Test app $it" }.toSet(),
        torPoweredApps = (1..3).map { "Test app $it" }.toSet(),
        protectedApps = setOf("Test app 5", "Test app 7"),
        onLoadLabel = { it }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppRoutingScreenPreviewAllProtected() {
    val nonTorPoweredApps = (4..15).map { "Test app $it" }.toSet()
    ScreenContent(
        apps = nonTorPoweredApps,
        torPoweredApps = (1..3).map { "Test app $it" }.toSet(),
        protectedApps = nonTorPoweredApps,
        isProtectAllAppsEnabled = true,
        onLoadLabel = { it }
    )
}
