package org.torproject.vpn.ui.about

import android.os.Bundle
import android.text.SpannableString
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.URLSpan
import android.text.style.UnderlineSpan
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.text.toSpannable
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import org.torproject.vpn.R
import org.torproject.vpn.databinding.FragmentAboutBinding
import org.torproject.vpn.ui.about.model.AboutFragmentViewModel
import org.torproject.vpn.ui.glide.ApplicationInfoModel
import org.torproject.vpn.utils.applyInsetsToViewPadding
import org.torproject.vpn.utils.syncStatusBarWithCollapsingToolbar

class AboutFragment : Fragment(R.layout.fragment_about), ClickHandler {

    private val viewModel: AboutFragmentViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentAboutBinding.bind(view)

        binding.viewModel = viewModel
        binding.lifecycleOwner = viewLifecycleOwner
        binding.handler = this
        binding.toolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }
        syncStatusBarWithCollapsingToolbar(binding.appBar)

        Glide.with(binding.root.context)
            .load(ApplicationInfoModel(viewModel.appId))
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .into(binding.ivAppIcon)

        binding.tvAboutDescription.text = getSpannableTextDescription()

        binding.tvAboutDescription.movementMethod = LinkMovementMethod.getInstance()
        binding.tvAboutDescription.setLinkTextColor(
            ContextCompat.getColor(binding.root.context, R.color.tertiary)
        )
        applyInsetsToViewPadding(
            view = binding.appBar,
            left = true,
            top = true,
            right = true,
            bottom = false
        )
        applyInsetsToViewPadding(
            binding.llContent,
            left = true,
            top = false,
            right = true,
            bottom = false
        )
        applyInsetsToViewPadding(
            binding.nsContent,
            left = false,
            top = false,
            right = false,
            bottom = true
        )
    }

    private fun getSpannableTextDescription(): SpannableString {
        val torProjectString = getString(R.string.tor_project)
        val description =
            getString(R.string.about_description_long, getString(R.string.tor_project))

        val html = "<a href=\"https://www.torproject.org/\">$torProjectString</a>"
        val hrefTorString = description.replace(torProjectString, html)

        val s = HtmlCompat.fromHtml(
            hrefTorString,
            HtmlCompat.FROM_HTML_MODE_COMPACT
        ).toSpannable()

        for (u in s.getSpans(0, s.length, URLSpan::class.java)) {
            s.setSpan(
                object : UnderlineSpan() {
                    override fun updateDrawState(tp: TextPaint) {
                        tp.isUnderlineText = false
                    }
                },
                s.getSpanStart(u),
                s.getSpanEnd(u),
                0
            )
        }

        return SpannableString(s)
    }

    override fun onDonateClicked(v: View) {
        val intent = viewModel.getDonateIntent()
        startActivity(intent)
    }
}
