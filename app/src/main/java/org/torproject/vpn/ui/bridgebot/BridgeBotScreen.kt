package org.torproject.vpn.ui.bridgebot

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.torproject.vpn.R
import org.torproject.vpn.ui.bridgebot.model.BotState
import org.torproject.vpn.ui.bridgebot.model.BridgeBotViewModel
import org.torproject.vpn.ui.composable.TopAppBar
import org.torproject.vpn.ui.preview.ThemePreviewProvider
import org.torproject.vpn.ui.theme.bridgeBotIconSize
import org.torproject.vpn.ui.theme.heightProgressIndicator
import org.torproject.vpn.ui.theme.spacingSizeBig
import org.torproject.vpn.ui.theme.spacingSizeLarge
import org.torproject.vpn.ui.theme.spacingSizeNormal
import org.torproject.vpn.ui.theme.spacingSizeUltra
import org.torproject.vpn.ui.theme.spacingSizeVerySmall

@Composable
fun BridgeBotScreen(onNavigateUp: () -> Unit, viewModel: BridgeBotViewModel = viewModel()) {
    val botState by viewModel.botState.collectAsStateWithLifecycle()
    val bridges by viewModel.bridges.collectAsStateWithLifecycle()

    val coroutineScope = rememberCoroutineScope()
    val snackBarHostState = remember { SnackbarHostState() }

    ScreenContent(
        onNavigateUp = onNavigateUp,
        botState = botState,
        bridges = bridges,
        onRequestBridges = { viewModel.requestBridges() },
        onSaveBridges = { viewModel.saveBridges() }
    )
}

@Composable
fun ScreenContent(
    onNavigateUp: () -> Unit = {},
    botState: BotState = BotState.IDLE,
    bridges: List<String> = emptyList(),
    snackBarHostState: SnackbarHostState = SnackbarHostState(),
    onRequestBridges: () -> Unit = {},
    onCancelRequest: () -> Unit = {},
    onSaveBridges: () -> Unit = {}
) {
    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackBarHostState)
        },
        topBar = {
            TopAppBar(
                title = stringResource(R.string.bridge_bot),
                onNavigateUp = onNavigateUp
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (botState == BotState.FETCHING) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heightProgressIndicator)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1F),
                verticalArrangement = Arrangement.spacedBy(
                    spacingSizeNormal,
                    Alignment.CenterVertically
                ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (botState) {
                    BotState.IDLE, BotState.FETCHING -> {
                        Image(
                            modifier = Modifier.requiredSize(bridgeBotIconSize),
                            painter = painterResource(R.drawable.ic_bridge_bot),
                            contentDescription = null
                        )

                        Text(
                            text = when (botState) {
                                BotState.IDLE -> stringResource(R.string.bot_msg_welcome)
                                BotState.FETCHING -> stringResource(R.string.fetching_bridges)
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    else -> {
                        Card(modifier = Modifier.padding(horizontal = spacingSizeUltra)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        top = spacingSizeBig,
                                        start = spacingSizeBig,
                                        end = spacingSizeBig,
                                        bottom = spacingSizeLarge
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.new_bridges_result),
                                    style = MaterialTheme.typography.headlineSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                bridges.fastForEach { bridge ->
                                    Text(
                                        text = bridge,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.padding(
                    horizontal = spacingSizeNormal,
                    vertical = spacingSizeVerySmall
                )
            ) {
                when (botState) {
                    BotState.IDLE -> {
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onRequestBridges
                        ) {
                            Text(
                                text = stringResource(R.string.new_bridges),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    else -> {
                        FilledTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onCancelRequest
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeBotScreenPreviewIdle() {
    ScreenContent()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeBotScreenPreviewFetching() {
    ScreenContent(botState = BotState.FETCHING)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeBotScreenPreviewSuccess() {
    ScreenContent(
        botState = BotState.SUCCESS,
        bridges = listOf(
            "obfs4 192.168.1.105 E63C75D8CA27794B034D18163C80A4DC7C9621B6 cert=e3b0c442 iat-mode=0",
            "obfs4 203.0.113.195 FBA329BA4F5FE648456C3A28BBAA3C7EBD118E08 cert=da39a3e iat-mode=0"
        )
    )
}
