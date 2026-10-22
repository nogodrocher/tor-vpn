package org.torproject.vpn.ui.bridgesettings.addbridges

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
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
    val isKeyboardVisible = WindowInsets.imeAnimationTarget.getBottom(LocalDensity.current) > 0
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val collapseTopBar = isKeyboardVisible && isLandscape

    // Landscape + keyboard leaves little vertical room: collapse the top bar to give it to the
    // input, and let it scroll back in (enterAlways) so Save stays reachable. Otherwise pinned
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(canScroll = { collapseTopBar })

    LaunchedEffect(collapseTopBar) {
        scrollBehavior.state.heightOffset =
            if (collapseTopBar) scrollBehavior.state.heightOffsetLimit else 0f
    }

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
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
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
                scrollBehavior = scrollBehavior,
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
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 8.dp, top = 16.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.bridge_address_dialog_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            BridgeTypeRow(
                onTypeSelected = { },
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            BridgeLinesInput(
                state = state,
                isLandscape = isLandscape,
                onEvent = onEvent
            )
        }
    }
}

/**
 * Input field for entering and managing bridge lines.
 *
 * Uses [BasicTextField] instead of [androidx.compose.material3.OutlinedTextField] because the container
 * requires a custom layout that hosts both a scrollable list of parsed bridge line chips ([BridgeLineChip])
 * and the active text input within a single outlined box.
 */
@Composable
private fun BridgeLinesInput(
    state: BridgeLinesViewModel.State,
    isLandscape: Boolean,
    onEvent: (BridgeLinesViewModel.Event) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val chipsScrollState = rememberScrollState()

    var wasFocused by rememberSaveable { mutableStateOf(false) }
    var inputHeight by remember { mutableIntStateOf(0) }

    // Restore focus if the input was focused before rotation, then keep the saved state in sync.
    // The initial unfocused value is skipped so it does not overwrite the restored state
    LaunchedEffect(Unit) {
        if (wasFocused) {
            focusRequester.requestFocus()
        }
        snapshotFlow { isFocused }.drop(1).collect { wasFocused = it }
    }

    // Landscape has little vertical room, so the field starts compact and grows with its content
    val minFieldHeight = if (isLandscape) 64.dp else 150.dp

    // Show the newest chip, which is added at the end of the list
    LaunchedEffect(state.bridgeLines.lastOrNull()) {
        chipsScrollState.animateScrollTo(chipsScrollState.maxValue)
    }

    // Keep the helper text above the keyboard when the keyboard or the field changes size
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(isFocused, inputHeight, imeBottom) {
        if (isFocused) {
            bringIntoViewRequester.bringIntoView()
        }
    }

    val borderColor = when {
        state.hasError -> MaterialTheme.colorScheme.error
        isFocused -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    BasicTextField(
        value = state.currentInputText,
        onValueChange = {
            onEvent(BridgeLinesViewModel.Event.UpdateInputText(it))
        },
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .padding(horizontal = 8.dp),
        interactionSource = interactionSource,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            Column(
                modifier = Modifier.onSizeChanged { inputHeight = it.height },
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box {
                    Column(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .heightIn(min = minFieldHeight, max = 200.dp)
                            .border(
                                border = BorderStroke(1.dp, borderColor),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.bridgeLines.isNotEmpty()) {
                            // Chips take the space left by the input line and scroll once they
                            // reach the max height
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(chipsScrollState)
                            ) {
                                for (line in state.bridgeLines) {
                                    BridgeLineChip(
                                        line = line,
                                        onClick = {
                                            onEvent(BridgeLinesViewModel.Event.EditBridgeLine(line))
                                        },
                                        onCloseClick = {
                                            onEvent(
                                                BridgeLinesViewModel.Event.RemoveBridgeLine(line)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            innerTextField()
                        }
                    }

                    Surface(
                        modifier = Modifier.padding(start = 16.dp),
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
                    // The bottom padding is part of the requested area, so it keeps a gap above the keyboard
                    modifier = Modifier
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .padding(bottom = 16.dp)
                )
            }
        }
    )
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
                selected = false,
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

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = onCloseClick,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    painter = painterResource(
                        if (isValid) R.drawable.ic_x_circle else R.drawable.warning_circle_fill
                    ),
                    contentDescription = stringResource(R.string.remove_bridge),
                    tint = if (isValid) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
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
            hasError = true
        )
    )
}
