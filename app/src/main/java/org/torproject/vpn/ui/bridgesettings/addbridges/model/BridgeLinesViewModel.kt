package org.torproject.vpn.ui.bridgesettings.addbridges.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType
import org.torproject.vpn.utils.bridgeType
import org.torproject.vpn.utils.isValidBridgeLine
import org.torproject.vpn.vpn.VpnStatusObservable

class BridgeLinesViewModel(
    private val preferenceHelper: PreferenceHelper,
    private val startVpn: () -> Unit
) : ViewModel() {

    private val _state = MutableStateFlow(
        preferenceHelper.bridgeLines.distinct().let { savedLines ->
            State(bridgeLines = savedLines, hasSavedBridges = savedLines.isNotEmpty())
        }
    )
    val state: StateFlow<State> = _state.asStateFlow()

    private val events = MutableSharedFlow<Event>(extraBufferCapacity = 1)

    init {
        updateStateForBridgeLines(_state.value.bridgeLines)

        events
            .filterIsInstance<Event.UpdateInputText>()
            .onEach { updateInputText(it.text) }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.AddBridgeLine>()
            .onEach { addBridgeLine(it.line) }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.RemoveBridgeLine>()
            .onEach { removeBridgeLine(it.line) }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.EditBridgeLine>()
            .onEach { editBridgeLine(it.line) }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.Save>()
            .onEach { save() }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.DismissDuplicateSnackbar>()
            .onEach {
                _state.update { currentState -> currentState.copy(showDuplicateSnackbar = false) }
            }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.ResetSaveSuccess>()
            .onEach {
                _state.update { currentState -> currentState.copy(isSaveSuccess = false) }
            }
            .launchIn(viewModelScope)
    }

    fun onEvent(event: Event) = events.tryEmit(event)

    private fun updateInputText(text: String) {
        if (!text.contains("\n")) {
            _state.update { it.copy(currentInputText = text) }
            return
        }

        val trimmed = removeEmptyLines(text)
        val lastLineEndsWithNewLine = text.endsWith("\n")
        val bridgeEntries = trimmed.split("\n")

        val entriesToProcess = if (lastLineEndsWithNewLine) {
            bridgeEntries
        } else {
            bridgeEntries.dropLast(1)
        }

        for (entry in entriesToProcess) {
            addBridgeLine(entry)
        }

        val remainingText = if (lastLineEndsWithNewLine) {
            ""
        } else {
            bridgeEntries.last()
        }

        _state.update { it.copy(currentInputText = remainingText) }
    }

    private fun addBridgeLine(line: String) {
        val trimmedLine = line.trim()
        if (trimmedLine.isEmpty()) return

        val currentList = _state.value.bridgeLines.toMutableList()
        if (currentList.contains(trimmedLine)) {
            _state.update { it.copy(showDuplicateSnackbar = true) }
            return
        }

        currentList.add(trimmedLine)
        updateStateForBridgeLines(currentList)
    }

    private fun removeBridgeLine(line: String) {
        val currentList = _state.value.bridgeLines.toMutableList()
        currentList.remove(line)
        updateStateForBridgeLines(currentList)
    }

    private fun editBridgeLine(line: String) {
        handleUnsavedBridges()
        removeBridgeLine(line)
        _state.update { it.copy(currentInputText = line) }
    }

    private fun handleUnsavedBridges() {
        val currentInput = _state.value.currentInputText
        if (currentInput.isNotBlank()) {
            val bridgeEntries = currentInput.split("\n")
            for (entry in bridgeEntries) {
                addBridgeLine(entry)
            }
            _state.update { it.copy(currentInputText = "") }
        }
    }

    private fun save() {
        handleUnsavedBridges()
        val currentLines = _state.value.bridgeLines
        val hasInvalid = currentLines.any { !it.isValidBridgeLine() }
        if (hasInvalid) {
            return
        }

        preferenceHelper.bridgeLines = currentLines
        if (currentLines.isEmpty()) {
            preferenceHelper.bridgeType = BridgeType.None
        } else {
            preferenceHelper.bridgeType = BridgeType.Manual
            updateVpnSettings()
        }

        _state.update { it.copy(isSaveSuccess = true) }
    }

    private fun updateVpnSettings() {
        if (VpnStatusObservable.isVPNActive()) {
            startVpn()
        }
    }

    private fun updateStateForBridgeLines(lines: List<String>) {
        val hasError = lines.any { !it.isValidBridgeLine() }
        val helperText = calculateHelperText(lines)
        _state.update { currentState ->
            currentState.copy(
                bridgeLines = lines,
                helperText = helperText,
                hasError = hasError
            )
        }
    }

    private fun calculateHelperText(bridgeLines: List<String>): HelperText {
        if (bridgeLines.isEmpty()) {
            return HelperText.Empty
        }

        val validationResults = bridgeLines.mapIndexed { index, line ->
            Triple(index + 1, line.isValidBridgeLine(), line.bridgeType())
        }

        val validCount = validationResults.count { it.second }
        val invalidCount = validationResults.count { !it.second }

        if (invalidCount > 0) {
            val firstInvalidIndex = validationResults.first { !it.second }.first
            return HelperText.InvalidBridges(invalidCount, firstInvalidIndex)
        }

        val uniqueTypes = validationResults.map { it.third }.toSet()
        if (uniqueTypes.size > 1) {
            return HelperText.MultipleTypes(validCount)
        }

        return HelperText.SingleType(validCount, uniqueTypes.first())
    }

    private fun removeEmptyLines(myString: CharSequence): CharSequence {
        val regex = Regex("\n\\s*\n")
        return myString.replace(regex, "")
    }

    data class State(
        val bridgeLines: List<String> = emptyList(),
        val currentInputText: String = "",
        val helperText: HelperText = HelperText.Empty,
        val hasError: Boolean = false,
        val hasSavedBridges: Boolean = false,
        val showDuplicateSnackbar: Boolean = false,
        val isSaveSuccess: Boolean = false
    ) {
        // Saving an empty list clears the saved bridges, so it is only allowed when there are some
        val isSaveEnabled: Boolean
            get() = !hasError &&
                (bridgeLines.isNotEmpty() || currentInputText.isNotBlank() || hasSavedBridges)
    }

    sealed interface Event {
        data class UpdateInputText(val text: String) : Event
        data class AddBridgeLine(val line: String) : Event
        data class RemoveBridgeLine(val line: String) : Event
        data class EditBridgeLine(val line: String) : Event
        data object Save : Event
        data object DismissDuplicateSnackbar : Event
        data object ResetSaveSuccess : Event
    }

    sealed interface HelperText {
        data object Empty : HelperText
        data class InvalidBridges(val invalidCount: Int, val firstInvalidIndex: Int) : HelperText
        data class MultipleTypes(val validCount: Int) : HelperText
        data class SingleType(val validCount: Int, val bridgeType: String?) : HelperText
    }
}
