package org.torproject.vpn.ui.base.view

import android.app.AlertDialog
import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.Window
import androidx.fragment.app.DialogFragment
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.R
import org.torproject.vpn.databinding.FragmentDialogBinding
import androidx.core.graphics.drawable.toDrawable

class BaseDialogFragment : DialogFragment(R.layout.fragment_dialog) {

    var onDismissed: (() -> Unit)? = null

    companion object {
        const val VIEW_TYPE: String = "viewType"
        const val EXTRA_APP_UID: String = "extra_app_uid"

        const val TYPE_REFRESH_ALL_CIRCUITS = 0
        const val TYPE_REFRESH_APP_CIRCUIT = 1
        const val TYPE_REQUEST_SCHEDULE_EXACT_ALARM = 2


        fun createRefreshAllCircuitsDialog(): BaseDialogFragment {
            val fragment = BaseDialogFragment()
            val args = Bundle()
            args.putInt(VIEW_TYPE, TYPE_REFRESH_ALL_CIRCUITS)
            fragment.arguments = args
            return fragment
        }

        fun createRefreshCircuitsForAppDialog(appUID: Int): BaseDialogFragment {
            val fragment = BaseDialogFragment()
            val args = Bundle()
            args.putInt(VIEW_TYPE, TYPE_REFRESH_APP_CIRCUIT)
            args.putInt(EXTRA_APP_UID, appUID)
            fragment.arguments = args
            return fragment
        }

        fun createRequestScheduleExactAlarmDialog(): BaseDialogFragment {
            val fragment = BaseDialogFragment()
            val args = Bundle()
            args.putInt(VIEW_TYPE, TYPE_REQUEST_SCHEDULE_EXACT_ALARM)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = FragmentDialogBinding.inflate(layoutInflater)

        bind(requireArguments().getInt(VIEW_TYPE), binding)
        val builder = AlertDialog.Builder(requireActivity())
        builder.setView(binding.root)
        val dialog = builder.create()
        dialog.window?.apply {
            setBackgroundDrawable(TRANSPARENT.toDrawable())
            requestFeature(Window.FEATURE_NO_TITLE)
        }


        return dialog
    }

    private fun bind(type: Int, binding: FragmentDialogBinding) {
        binding.tvActionCancel.setOnClickListener{ _ ->
            dismiss()
        }
        binding.tvAction.setText(R.string.action_refresh)

        when (type) {
            TYPE_REFRESH_ALL_CIRCUITS -> {
                binding.ivHeader.setImageResource(R.drawable.ic_refresh_all)
                binding.tvHeader.setText(R.string.refresh_all_circuits)
                binding.tvDescription.setText(R.string.reload_all_circuits_description)
                binding.tvAction.setOnClickListener { _ ->
                    try {
                        OnionMasq.refreshCircuits()
                    } catch (e: ProxyStoppedException) {
                        e.printStackTrace()
                    }
                    dismiss()
                }
            }
            TYPE_REFRESH_APP_CIRCUIT -> {
                binding.ivHeader.setImageResource(R.drawable.ic_refresh_circuit)
                binding.tvHeader.setText(R.string.reload_app_circuits)
                binding.tvDescription.setText(R.string.reload_app_circuits_description)
                binding.tvAction.setOnClickListener { _ ->
                    arguments?.getInt(EXTRA_APP_UID)?.let {
                        try {
                            OnionMasq.refreshCircuitsForApp(it.toLong())
                        } catch (e: ProxyStoppedException) {
                            e.printStackTrace()
                        }
                    }
                    dismiss()
                }
            }
            TYPE_REQUEST_SCHEDULE_EXACT_ALARM -> {
                binding.ivHeader.setImageResource(R.drawable.ic_gear)
                binding.tvHeader.setText(R.string.exact_alarm_permission_title)
                binding.tvDescription.setText(R.string.exact_alarm_permission_message)
                binding.tvActionCancel.setText(android.R.string.cancel)
                binding.tvAction.setText(R.string.action_open_settings)
                binding.tvAction.setOnClickListener {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.fromParts("package", requireContext().packageName, null)
                        }
                        startActivity(intent)
                    }
                    dismiss()
                }
            } else -> {}
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        onDismissed?.invoke()
    }

}
