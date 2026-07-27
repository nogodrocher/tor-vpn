package org.torproject.vpn.ui.iconsetting

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import org.torproject.vpn.R
import org.torproject.vpn.databinding.FragmentIconsettingBinding
import org.torproject.vpn.ui.iconsetting.data.LauncherAdapter
import org.torproject.vpn.ui.iconsetting.model.IconSettingFragmentViewModel
import org.torproject.vpn.utils.setupFragmentContainerInsets

class IconSettingFragment: Fragment(R.layout.fragment_iconsetting) {
    private val viewModel: IconSettingFragmentViewModel by viewModels()
    private var _binding: FragmentIconsettingBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentIconsettingBinding.bind(view)
        binding.viewModel = viewModel
        binding.lifecycleOwner = viewLifecycleOwner
        binding.toolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }

        val adapter = LauncherAdapter(viewModel.launcherList.value!!, viewModel::onLauncherSelected)
        binding.layoutAppIcons.rvHorizontalAppIcons.adapter = adapter
        viewModel.launcherList.observe(viewLifecycleOwner) {
            adapter.update(it)
        }
        setupFragmentContainerInsets(binding.nsContent, binding.appBar)

    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.layoutAppIcons.rvHorizontalAppIcons.adapter = null
        _binding = null
    }
}
