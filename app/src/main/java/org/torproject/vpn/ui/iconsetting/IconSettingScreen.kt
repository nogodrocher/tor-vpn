package org.torproject.vpn.ui.iconsetting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.torproject.vpn.R
import org.torproject.vpn.ui.composable.LauncherListItem
import org.torproject.vpn.ui.composable.TopAppBar
import org.torproject.vpn.ui.iconsetting.model.IconSettingViewModel
import org.torproject.vpn.ui.iconsetting.model.Launcher
import org.torproject.vpn.ui.iconsetting.model.LauncherDefault
import org.torproject.vpn.ui.preview.ThemePreviewProvider
import org.torproject.vpn.ui.theme.spacingSizeNormal
import org.torproject.vpn.ui.theme.spacingSizeVerySmall

@Composable
fun IconSettingScreen(onNavigateUp: () -> Unit, viewModel: IconSettingViewModel = viewModel()) {
    val currentLauncher by viewModel.currentLauncher.collectAsStateWithLifecycle()

    ScreenContent(
        currentLauncher = currentLauncher,
        onNavigateUp = onNavigateUp,
        onSetLauncherIcon = { id -> viewModel.setLauncherIcon(id) }
    )
}

@Composable
fun ScreenContent(
    currentLauncher: Launcher = LauncherDefault,
    launchers: List<Launcher> = Launcher.entries,
    onNavigateUp: () -> Unit = {},
    onSetLauncherIcon: (id: String) -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                onNavigateUp = onNavigateUp,
                title = stringResource(R.string.app_icon)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(
                    top = paddingValues.calculateTopPadding(),
                    start = spacingSizeNormal,
                    end = spacingSizeNormal
                ),
            verticalArrangement = Arrangement.spacedBy(spacingSizeVerySmall)
        ) {
            Text(
                text = stringResource(R.string.launcher_hint),
                style = MaterialTheme.typography.bodyMedium
            )

            FlowRow(
                modifier = Modifier.padding(vertical = spacingSizeVerySmall),
                horizontalArrangement = Arrangement.spacedBy(spacingSizeVerySmall)
            ) {
                launchers.fastForEach { launcher ->
                    LauncherListItem(
                        launcher = launcher,
                        isSelected = launcher == currentLauncher,
                        onClick = { onSetLauncherIcon(launcher.id) }
                    )
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun IconSettingScreenPreview() {
    ScreenContent()
}
