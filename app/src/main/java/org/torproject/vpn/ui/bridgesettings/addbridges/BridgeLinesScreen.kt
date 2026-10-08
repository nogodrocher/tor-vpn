package org.torproject.vpn.ui.bridgesettings.addbridges

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import org.torproject.vpn.R
import org.torproject.vpn.ui.bridgesettings.addbridges.model.BridgeLinesViewModel
import org.torproject.vpn.ui.composable.TopAppBar
import org.torproject.vpn.ui.preview.ThemePreviewProvider
import org.torproject.vpn.utils.getBridgeTypeLabelRes
import org.torproject.vpn.utils.isValidBridgeLine

@Composable
fun BridgeLinesScreen(
    state: BridgeLinesViewModel.State,
    onEvent: (BridgeLinesViewModel.Event) -> Unit = {},
    onNavigateUp: () -> Unit = {}
) {
    val snackBarHostState = remember { SnackbarHostState() }
    val duplicateMessage = stringResource(R.string.duplicate_addresses)

    LaunchedEffect(state.showDuplicateSnackbar) {
        if (state.showDuplicateSnackbar) {
            snackBarHostState.showSnackbar(duplicateMessage)
            onEvent(BridgeLinesViewModel.Event.DismissDuplicateSnackbar)
        }
    }

    LaunchedEffect(state.isSaveSuccess) {
        if (state.isSaveSuccess) {
            onEvent(BridgeLinesViewModel.Event.ResetSaveSuccess)
            onNavigateUp()
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackBarHostState,
                modifier = Modifier.imePadding()
            )
        },
        topBar = {
            TopAppBar(
                title = stringResource(R.string.add_bridge),
                navigationIcon = painterResource(R.drawable.ic_x),
                onNavigateUp = onNavigateUp,
                actions = {
                    TextButton(
                        onClick = { onEvent(BridgeLinesViewModel.Event.Save) },
                        enabled = state.isSaveEnabled
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(dimensionResource(R.dimen.default_padding)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.default_padding))
        ) {
            Text(
                text = stringResource(R.string.bridge_address_dialog_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.compact_padding))
            )

            BridgeTypeRow(
                selectedTypeLabelRes = null,
                onTypeSelected = { },
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            val borderColor = if (state.hasError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.outline
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimensionResource(R.dimen.compact_padding))
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .border(
                            border = BorderStroke(1.dp, borderColor),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 150.dp, max = 300.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (line in state.bridgeLines) {
                            BridgeLineChip(
                                line = line,
                                onClick = {
                                    onEvent(BridgeLinesViewModel.Event.EditBridgeLine(line))
                                },
                                onCloseClick = {
                                    onEvent(BridgeLinesViewModel.Event.RemoveBridgeLine(line))
                                }
                            )
                        }

                        BasicTextField(
                            value = state.currentInputText,
                            onValueChange = {
                                onEvent(BridgeLinesViewModel.Event.UpdateInputText(it))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .padding(start = 16.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = stringResource(R.string.bridge_addresses),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.hasError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            Text(
                text = getHelperText(state.helperText),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.hasError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.compact_padding))
            )
        }
    }
}

@Composable
private fun getHelperText(helperText: BridgeLinesViewModel.HelperText): String {
    return when (helperText) {
        BridgeLinesViewModel.HelperText.Empty -> stringResource(R.string.action_paste_bridges)
        is BridgeLinesViewModel.HelperText.InvalidBridges -> pluralStringResource(
            R.plurals.n_invalid_bridges,
            helperText.invalidCount,
            helperText.invalidCount,
            helperText.firstInvalidIndex
        )
        is BridgeLinesViewModel.HelperText.MultipleTypes -> pluralStringResource(
            R.plurals.n_bridges,
            helperText.validCount,
            helperText.validCount
        )
        is BridgeLinesViewModel.HelperText.SingleType -> {
            val typeLabel =
                getBridgeTypeLabelRes(helperText.bridgeType)?.let { stringResource(it) } ?: ""
            pluralStringResource(
                R.plurals.n_bridges,
                helperText.validCount,
                "${helperText.validCount} $typeLabel".trim()
            )
        }
    }
}

@Composable
fun BridgeTypeRow(
    onTypeSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedTypeLabelRes: Int? = null,
    typeLabels: List<Int> = listOf(
        R.string.snowflake_label,
        R.string.obfs4_label,
        R.string.webtunnel_label
    )
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val chipColors = FilterChipDefaults.filterChipColors(
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

        typeLabels.forEach { labelRes ->
            FilterChip(
                selected = selectedTypeLabelRes == labelRes,
                onClick = { onTypeSelected(labelRes) },
                label = { Text(text = stringResource(labelRes)) },
                colors = chipColors
            )
        }
    }
}

@Composable
private fun BridgeLineChip(line: String, onClick: () -> Unit, onCloseClick: () -> Unit) {
    val isValid = line.isValidBridgeLine()
    val backgroundColor = MaterialTheme.colorScheme.surfaceContainer
    val contentColor = MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = onCloseClick,
                modifier = Modifier.size(24.dp)
            ) {
                if (isValid) {
                    Icon(
                        painter = painterResource(R.drawable.ic_x),
                        contentDescription = stringResource(R.string.remove_bridge),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.warning_circle_fill),
                        contentDescription = stringResource(R.string.remove_bridge),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeLinesInitialScreenPreview() {
    BridgeLinesScreen(
        state = BridgeLinesViewModel.State()
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeLinesScreenPreview() {
    BridgeLinesScreen(
        state = BridgeLinesViewModel.State(
            bridgeLines = listOf(
                "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345678 cert=abc iat-mode=0",
                "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345673 cert=abc iat-mode=0"
            ),
            helperText = BridgeLinesViewModel.HelperText.SingleType(2, "obfs4")
        )
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BridgeLinesScreenErrorPreview() {
    BridgeLinesScreen(
        state = BridgeLinesViewModel.State(
            bridgeLines = listOf(
                "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345678 cert=abc iat-mode=0",
                "invalid_bridge_line"
            ),
            helperText = BridgeLinesViewModel.HelperText.InvalidBridges(1, 2),
            hasError = true,
            isSaveEnabled = false
        )
    )
}
