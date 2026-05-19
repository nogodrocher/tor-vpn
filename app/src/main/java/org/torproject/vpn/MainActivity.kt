package org.torproject.vpn

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import android.graphics.Color
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.torproject.vpn.databinding.ActivityMainBinding
import org.torproject.vpn.utils.applyInsetsToViewPadding
import org.torproject.vpn.utils.navigateSafe

class MainActivity : AppCompatActivity() {
    private var _binding: ActivityMainBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: MainActivityViewModel
    lateinit var navController: NavController
    companion object {
        const val KEY_ACTION = "ACTION"
        val ACTION_REQUEST_VPN_PERMISSON = MainActivity::class.java.simpleName + ".ACTION_REQUEST_VPN_PERMISSON"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityMainBinding.inflate(layoutInflater)
        viewModel = ViewModelProvider(this)[MainActivityViewModel::class.java]
        setContentView(binding.root)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val navView: BottomNavigationView = binding.navView
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment_activity_main) as NavHostFragment
        navController = navHostFragment.navController

        applyInsetsToViewPadding(navView, true, false, true, true)

        navView.setupWithNavController(navController)

        val appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.navigation_connect,
                R.id.navigation_help,
                R.id.configure_fragment
            )
        )
        navController.addOnDestinationChangedListener { _: NavController, destination: NavDestination, _: Bundle? ->
            if (appBarConfiguration.topLevelDestinations.contains(destination.id)) {
                showBottomNavigationView(navView)
            } else {
                hideBottomNavigationView(navView)
            }
        }

        handleIntentAction()

        binding.navView.addOnLayoutChangeListener { view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            viewModel.setNavigationBarHeight(bottom - top)
            if (!appBarConfiguration.topLevelDestinations.contains(navController.currentDestination?.id)) {
                hideBottomNavigationView(view as BottomNavigationView, false)
            }
        }
    }

    private fun handleIntentAction() {
        intent?.let { intent ->
            when (intent.action) {
                ACTION_REQUEST_VPN_PERMISSON -> {
                    val bundle = Bundle()
                    bundle.putString(KEY_ACTION, ACTION_REQUEST_VPN_PERMISSON)
                    navController.navigateSafe(R.id.navigation_connect, bundle)
                }

                else -> {}
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentAction()
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp() || super.onSupportNavigateUp()
    }

    private fun isGestureNavigation(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val insets = ViewCompat.getRootWindowInsets(binding.root) ?: return false
        val tappable = insets.getInsets(WindowInsetsCompat.Type.tappableElement())
        return tappable.bottom == 0
    }

    private fun hideBottomNavigationView(view: BottomNavigationView, animate: Boolean = true) {
        view.clearAnimation()
        val duration = if (animate) 300L else 0L
        view.animate().translationY(view.height.toFloat()).duration = duration
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            window.isNavigationBarContrastEnforced = true
        }
        if (!isGestureNavigation()) {
            @Suppress("DEPRECATION")
            window.navigationBarColor = 0x80000000.toInt()
        }
    }

    private fun showBottomNavigationView(view: BottomNavigationView, animate: Boolean = true) {
        view.clearAnimation()
        val duration = if (animate) 300L else 0L
        view.animate().translationY(0f).duration = duration
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            window.isNavigationBarContrastEnforced = false
        }
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}