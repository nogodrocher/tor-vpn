package org.torproject.vpn.ui.approuting.data

import android.annotation.SuppressLint
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.navigation.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import org.torproject.vpn.R
import org.torproject.vpn.databinding.AppRoutingErrorCardBinding
import org.torproject.vpn.databinding.AppRoutingTableHeaderBinding
import org.torproject.vpn.databinding.AppShowAppsViewBinding
import org.torproject.vpn.databinding.AppSwitchItemViewBinding
import org.torproject.vpn.databinding.AppTitleViewBinding
import org.torproject.vpn.databinding.HorizontalRecyclerViewItemBinding
import org.torproject.vpn.ui.approuting.AppRoutingFragmentDirections
import org.torproject.vpn.ui.approuting.model.AppItemModel
import org.torproject.vpn.ui.glide.ApplicationInfoModel
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.navigateSafe

class AppListAdapter(
    list: List<AppItemModel> = emptyList(),
    private var torAppsAdapter: TorAppsAdapter,
    var preferenceHelper: PreferenceHelper
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val SECTION_HEADER_VIEW = 0
        const val CELL = 1
        const val HORIZONTAL_RECYCLER_VIEW = 2
        const val TABLE_HEADER_VIEW = 3
        const val SHOW_APPS_VIEW = 4
        const val ERROR_CARD_VIEW = 5

        val TAG: String = AppListAdapter::class.java.simpleName
    }

    var items: MutableList<AppItemModel> = list.toMutableList()
    var onItemModelChanged: ((pos: Int, item: AppItemModel) -> Unit)? = null
    var onProtectAllAppsChanged: ((isChecked: Boolean) -> Unit)? = null
    var onRetryClicked: (() -> Unit)? = null
    private var isExpanded = false
    private var isErrorVisible = false

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val viewHolder: RecyclerView.ViewHolder = when (viewType) {
            CELL -> AppListItemViewHolder(AppSwitchItemViewBinding.inflate(LayoutInflater.from(parent.context), parent, false))
            HORIZONTAL_RECYCLER_VIEW -> {
                Log.d(TAG, "setting horizontal RV adapter and LLM")
                val binding = HorizontalRecyclerViewItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                binding.rvHorizontalAppIcons.adapter = torAppsAdapter
                HorizontalRecyclerViewItemViewHolder(binding)
            }
            TABLE_HEADER_VIEW -> TableHeaderViewHolder(AppRoutingTableHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false))
            SHOW_APPS_VIEW -> ShowAppsViewHolder(AppShowAppsViewBinding.inflate(LayoutInflater.from(parent.context), parent, false))
            ERROR_CARD_VIEW -> ErrorCardViewHolder(AppRoutingErrorCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))
            else -> AppListTitleViewHolder(AppTitleViewBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }
        return viewHolder
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        onBindViewHolder(holder, position)
    }
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (items[position].viewType) {
            SECTION_HEADER_VIEW -> (holder as AppListTitleViewHolder).bind(items[position])
            HORIZONTAL_RECYCLER_VIEW -> (holder as HorizontalRecyclerViewItemViewHolder).bind(items[position], torAppsAdapter)
            CELL -> (holder as AppListItemViewHolder).bind(items[position])
            TABLE_HEADER_VIEW -> (holder as TableHeaderViewHolder).bind(items[position])
            SHOW_APPS_VIEW -> (holder as ShowAppsViewHolder).bind(items[position])
            ERROR_CARD_VIEW -> (holder as ErrorCardViewHolder).bind()
        }
    }

    override fun getItemCount(): Int {
        if (isExpanded) return items.size
        val showAppsIndex = items.indexOfFirst { it.viewType == SHOW_APPS_VIEW }
        if (showAppsIndex == -1) return items.size
        return showAppsIndex + 1
    }

    override fun getItemViewType(position: Int): Int {
        return items[position].viewType
    }

    fun updateProtectAllAppsSwitch(protected: Boolean) {
        if (items.isEmpty()) {
            return
        }
        val tableViewHeaderIndex = items.indexOfFirst { model -> model.viewType == TABLE_HEADER_VIEW }
        if (tableViewHeaderIndex == -1) {
            throw IllegalStateException("TableViewHeader is missing. This should never happen")
        }
        items[tableViewHeaderIndex].protectAllApps = protected
        notifyItemChanged(0)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun update(list: List<AppItemModel>) {
        val mutableList = list
            .map { it.copy() }
            .toMutableList()
        mutableList.add(0, AppItemModel(TABLE_HEADER_VIEW, preferenceHelper.protectAllApps))

        if (items.isEmpty()) {
            items = mutableList
            notifyDataSetChanged()
            return
        }

        val changedPositions = getChangedItemRanges(items, mutableList)
        items = mutableList

        for (position in changedPositions) {
            notifyItemRangeChanged(position.first, position.second)
        }
    }

    fun showErrorCard() {
        if (isErrorVisible) return
        isErrorVisible = true
        items.add(1, AppItemModel(ERROR_CARD_VIEW))
        notifyItemInserted(1)
    }

    fun hideErrorCard() {
        if (!isErrorVisible) return
        isErrorVisible = false
        val errorIndex = items.indexOfFirst { it.viewType == ERROR_CARD_VIEW }
        if (errorIndex != -1) {
            items.removeAt(errorIndex)
            notifyItemRemoved(errorIndex)
        }
    }

    inner class ShowAppsViewHolder(val binding: AppShowAppsViewBinding) :
        RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("NotifyDataSetChanged")
        fun bind(appItem: AppItemModel) {
            val ctx = binding.root.context
            if (isExpanded) {
                binding.tvTitle.text = ctx.getString(R.string.app_routing_hide_apps, appItem.text)
            } else {
                binding.tvTitle.text = ctx.getString(R.string.app_routing_show_apps, appItem.text)
            }
            binding.root.setOnClickListener {
                isExpanded = !isExpanded
                if (isExpanded) {
                    binding.ivIcon.setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.carat_up))
                } else {
                    binding.ivIcon.setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.carat_down))
                }
                notifyDataSetChanged()
            }
        }
    }

    internal class AppListTitleViewHolder(val binding: AppTitleViewBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(appItem: AppItemModel) {
            binding.tvTitle.text = appItem.text
        }
    }

    inner class AppListItemViewHolder(val binding: AppSwitchItemViewBinding) :
        RecyclerView.ViewHolder(binding.root) {
        private val TAG = "AppListItemViewHolder";

        fun bind(appItem: AppItemModel) {
            appItem.appId?.also {
                Log.d("--->", "load icn for ${appItem.appId}")
                Glide.with(binding.root.context)
                    .load(ApplicationInfoModel(appItem.appId))
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .dontAnimate()
                    .let { requestBuilder ->
                        binding.ivAppImage.drawable?.let {
                            requestBuilder.placeholder(it)
                        } ?: run {
                            requestBuilder
                        }
                    }
                    .into(binding.ivAppImage)
            } ?: run {
                binding.ivAppImage.setImageDrawable(null)
            }
            binding.tvTitle.text = appItem.text
            binding.ivGmsLabel.isVisible = appItem.gmsUsage?.usesGoogleServices == true
            binding.ivNoInternet.isVisible = appItem.hasInternetPermission == false
            val isRoutingEnabled = appItem.isRoutingEnabled == true
            binding.ivCircuit.isVisible = isRoutingEnabled
            binding.smItemSwitch.isChecked = isRoutingEnabled
            binding.root.setOnClickListener {
                if (appItem.appId != null && appItem.uid != null) {
                    val action =
                        AppRoutingFragmentDirections.actionNavigationAppRoutingToAppDetailFragment(
                            argAppUID = appItem.uid,
                            argAppId = appItem.appId,
                            argAppName = appItem.text,
                            argIsBrowser = appItem.isBrowserApp ?: false,
                            argHasTorSupport = appItem.hasTorSupport ?: false
                        )
                    binding.root.findNavController().navigateSafe(action)
                }
            }
            binding.smItemSwitch.setOnCheckedChangeListener { switchBtn, isChecked ->
                if (switchBtn.isPressed) {
                    val currentPos = bindingAdapterPosition
                    if (currentPos != RecyclerView.NO_POSITION) {
                        val itemModel = items[currentPos]
                        itemModel.isRoutingEnabled = isChecked
                        binding.ivCircuit.isVisible = isChecked
                        // Calculate the data position offset:
                        // - 1 for the header view
                        // - 2 for the error card if it's currently visible
                        val offset = 1 + (if (isErrorVisible) 1 else 0)
                        onItemModelChanged?.invoke(currentPos - offset, itemModel)
                    }
                }
            }
        }
    }

    internal class HorizontalRecyclerViewItemViewHolder(val binding: HorizontalRecyclerViewItemBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(
            appItem: AppItemModel,
            adapter: TorAppsAdapter
        ) {
            appItem.appList?.also {
                Log.d("--", "updateAppList $it")
                adapter.update(it)
            }
        }
    }

    inner class TableHeaderViewHolder(val binding: AppRoutingTableHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AppItemModel) {
            binding.smProtectAllApps.isChecked = item.protectAllApps == true
            binding.smProtectAllApps.setOnCheckedChangeListener { switchBtn, isChecked ->
                if (switchBtn.isPressed) {
                    onProtectAllAppsChanged?.invoke(isChecked)
                }
            }
        }
    }

    inner class ErrorCardViewHolder(val binding: AppRoutingErrorCardBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            binding.btnRetry.setOnClickListener {
                onRetryClicked?.invoke()
            }
        }
    }
}
