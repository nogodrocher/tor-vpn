package org.torproject.vpn.ui.bridgesettings

import android.content.Context
import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.launch
import org.torproject.vpn.R
import org.torproject.vpn.databinding.ChipItemBinding
import org.torproject.vpn.databinding.FragmentBridgelinesBinding
import org.torproject.vpn.ui.bridgesettings.model.BridgeLinesFragmentViewModel
import org.torproject.vpn.utils.applyInsetsToViewPadding
import org.torproject.vpn.utils.isValidBridgeLine

class BridgeLinesFragment: Fragment(R.layout.fragment_bridgelines), OnSharedPreferenceChangeListener {

    companion object {
        val TAG = BridgeLinesFragment::class.java.simpleName
    }

    private lateinit var viewModel: BridgeLinesFragmentViewModel
    private var _binding: FragmentBridgelinesBinding? = null
    private val binding get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this)[BridgeLinesFragmentViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentBridgelinesBinding.bind(view)

        binding.toolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.save -> {
                    handleUnsavedBridges()
                    val savedSuccessfully = viewModel.save()
                    if (savedSuccessfully) {
                        findNavController().popBackStack()
                    }
                    return@setOnMenuItemClickListener savedSuccessfully

                }
                else -> return@setOnMenuItemClickListener false
            }
        }
        binding.textinputBridges.doAfterTextChanged { text ->
            if (text.isNullOrBlank() || !text.contains("\n")) {
                return@doAfterTextChanged
            }
            val trimmed = removeEmptyLines(text)
            val lastLineEndsWithNewLine = text.endsWith("\n")
            val bridgeEntries = trimmed.split("\n")

            val entriesToProcess = if (lastLineEndsWithNewLine) bridgeEntries else bridgeEntries.dropLast(1)
            for (element in entriesToProcess) {
                handleBridgeLine(binding, element)
            }

            if (lastLineEndsWithNewLine) {
                binding.textinputBridges.text = null
            } else {
                binding.textinputBridges.setText(bridgeEntries.last())
                binding.textinputBridges.text?.let { binding.textinputBridges.setSelection(it.length) }
            }

        }

        viewModel.bridgeLines.value?.let { initialBridgeLines ->
            for (line in initialBridgeLines) {
                addChipView(binding, line)
            }
        }

        viewModel.bridgeLines.observe(viewLifecycleOwner) { bridgeLines ->
            val hasError = bridgeLines.any { !it.isValidBridgeLine() }
            updateBridgeState(hasError)
        }

        binding.textinputBridges.requestFocus()
        val imm = binding.root.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(binding.textinputBridges, 0)

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.helperText.collect { helperText ->
                    binding.tvHelpline.text = helperText
                }
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootScrollviewContainer) { view, windowInsets ->
            val systemBarInsets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutoutInsets = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(
                left = systemBarInsets.left + cutoutInsets.left,
                top = view.paddingTop,
                right = systemBarInsets.right + cutoutInsets.right,
                bottom = systemBarInsets.bottom + cutoutInsets.bottom
            )
            windowInsets
        }
        applyInsetsToViewPadding(binding.appBar, left = true, top = true, right = true, bottom = false)
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun removeEmptyLines(myString: CharSequence): CharSequence {
        val regex = Regex("\n\\s*\n")
        return myString.replace(regex, "")

    }

    private fun handleBridgeLine(binding: FragmentBridgelinesBinding, value: String) {
        val trimmedLine = value.trim()
        if (trimmedLine.isNotEmpty() && viewModel.addBridgeLine(trimmedLine)) {
            addChipView(binding, trimmedLine)
        }
    }


    private fun handleUnsavedBridges() {
        _binding?.textinputBridges?.text?.let { unSavedBridges ->
            val bridgeEntries = unSavedBridges.split("\n")

            for (element in bridgeEntries) {
                handleBridgeLine(binding, element)
            }
            binding.textinputBridges.text = null
        }
    }

    private fun addChipView(rootBinding: FragmentBridgelinesBinding, value: String) {
        val chipBinding = ChipItemBinding.inflate(layoutInflater)
        chipBinding.chip.text = value
        chipBinding.chip.setOnCloseIconClickListener {
            viewModel.removeBridgeLine(chipBinding.chip.text!!.toString())
            rootBinding.chipContainer.removeView(chipBinding.chip)
        }
        chipBinding.chip.setOnClickListener {
            handleUnsavedBridges()
            val newText = chipBinding.chip.text?.toString() ?: ""
            val textInput = rootBinding.textinputBridges
            textInput.setText(newText)
            textInput.text?.let { textInput.setSelection(it.length) }
            viewModel.removeBridgeLine(newText)
            rootBinding.chipContainer.removeView(chipBinding.chip)
            textInput.requestFocus()
            val imm = rootBinding.root.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(textInput, 0)
        }
        context?.let {
            chipBinding.chip.closeIconContentDescription = it.getString(R.string.remove_bridge)
            if (!value.isValidBridgeLine()){
                chipBinding.chip.closeIcon = ContextCompat.getDrawable(requireContext(), R.drawable.warning_circle_fill)
                chipBinding.chip.closeIcon?.setTint(ContextCompat.getColor(requireContext(),R.color.error))
            }
        }
        rootBinding.chipContainer.addView(chipBinding.chip)
        chipBinding.chip.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
    }

    private fun updateBridgeState(isError: Boolean) {
        // Disable menu if there are errors
        binding.toolbar.menu.findItem(R.id.save)?.isEnabled = !isError
        val containerBackground = if (isError) R.drawable.round_material_edittext_outline_error else R.drawable.round_material_edittext_outline
        val textColor = if (isError) R.color.error else R.color.primary

        binding.scrollViewContainer.setBackgroundResource(containerBackground)
        val color = ContextCompat.getColor(requireContext(), textColor)
        binding.tvBridgeAddress.setTextColor(color)
        binding.tvHelpline.setTextColor(color)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
    }
}
