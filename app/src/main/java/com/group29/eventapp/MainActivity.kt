package com.group29.eventapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.common.UserRole
import com.group29.eventapp.databinding.ActivityMainBinding
import com.group29.eventapp.fcm.FcmTokenManager
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private var isSyncingBottomNav = false
    private var inflatedMenuRole: UserRole? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* no-op */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Bật hiển thị tràn viền (Edge-to-Edge) chuẩn Material 3
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.navHostFragment) as NavHostFragment
        navController = navHostFragment.navController

        setupWindowInsets()
        setupBottomNavigation()
        observeSession()
        requestNotificationPermissionIfNeeded()
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        val deepLinkUri: Uri? = incoming.data ?: incoming.getStringExtra("deepLink")
            ?.takeIf { it.isNotBlank() }
            ?.let(Uri::parse)

        val typeExtra = incoming.getStringExtra("type")
        val targetId = incoming.getStringExtra("targetId")
        val eventId = incoming.getStringExtra("eventId")

        if (deepLinkUri != null && deepLinkUri.scheme == "eventhub") {
            when (deepLinkUri.host) {
                "reset-password" -> {
                    val token = deepLinkUri.getQueryParameter("token").orEmpty()
                    navController.navigate(R.id.resetPasswordFragment, bundleOf("token" to token))
                    return
                }
                "waitlist" -> if (SessionManager.isLoggedIn.value) {
                    val dest = if (deepLinkUri.path?.contains("offer") == true) {
                        R.id.seatOfferFragment
                    } else {
                        R.id.waitlistJoinFragment
                    }
                    navController.navigate(dest, bundleOf("eventId" to (eventId ?: deepLinkUri.getQueryParameter("eventId") ?: "event_4")))
                    return
                }
                "capsules" -> if (SessionManager.isLoggedIn.value) {
                    val capsuleId = targetId ?: deepLinkUri.getQueryParameter("targetId")
                    if (!capsuleId.isNullOrBlank()) {
                        navController.navigate(R.id.capsuleDetailFragment, bundleOf("capsuleId" to capsuleId))
                    } else {
                        navController.navigate(R.id.capsuleVaultFragment)
                    }
                    return
                }
                "missions" -> if (SessionManager.isLoggedIn.value) {
                    val missionId = targetId ?: deepLinkUri.getQueryParameter("targetId")
                    if (!missionId.isNullOrBlank()) {
                        navController.navigate(
                            R.id.secretMissionDetailFragment,
                            bundleOf("missionId" to missionId, "eventId" to (eventId ?: "event_2"))
                        )
                    } else {
                        navController.navigate(R.id.secretMissionInboxFragment)
                    }
                    return
                }
                "networking" -> if (SessionManager.isLoggedIn.value) {
                    navController.navigate(R.id.smartMatchFragment)
                    return
                }
            }
        }

        if (!typeExtra.isNullOrBlank() && SessionManager.isLoggedIn.value) {
            navController.navigate(R.id.notificationFragment)
        }
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot) { _, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

            // Đẩy layout xuống dưới status bar và tai thỏ / camera đục lỗ
            binding.mainRoot.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right
            )

            // Xử lý thanh điều hướng cử chỉ (Gesture bar) ở dưới đáy:
            // - Nếu thanh bottomNav đang hiển thị: bottomNav nhận padding đáy để icon/label không bị che
            // - Nếu bottomNav ẩn (màn hình chi tiết): navHostFragment nhận padding đáy hoặc IME
            val bottomInset = maxOf(systemBars.bottom, ime.bottom)
            if (binding.bottomNav.visibility == View.VISIBLE) {
                binding.bottomNav.updatePadding(bottom = systemBars.bottom)
                binding.navHostFragment.updatePadding(bottom = 0)
            } else {
                binding.bottomNav.updatePadding(bottom = 0)
                binding.navHostFragment.updatePadding(bottom = bottomInset)
            }

            insets
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNav.setOnItemReselectedListener {
            // No-op: Ngăn việc nạp lại Fragment khi nhấn lại tab đang mở
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            if (isSyncingBottomNav) return@setOnItemSelectedListener true

            val targetId = when (item.itemId) {
                // Attendee Tabs
                R.id.nav_home -> R.id.homeFragment
                R.id.nav_explore -> R.id.searchFilterFragment
                R.id.nav_my_events -> R.id.myEventsFragment
                R.id.nav_networking -> R.id.smartMatchFragment
                R.id.nav_profile -> R.id.profileFragment

                // Organizer Tabs
                R.id.nav_org_overview -> R.id.organizerDashboardFragment
                R.id.nav_org_events -> R.id.homeFragment
                R.id.nav_org_scan -> R.id.organizerScannerFragment
                R.id.nav_org_quests -> R.id.organizerQuestEditorFragment
                R.id.nav_org_profile -> R.id.profileFragment
                else -> return@setOnItemSelectedListener false
            }

            if (navController.currentDestination?.id == targetId) {
                return@setOnItemSelectedListener true
            }

            val isOrg = SessionManager.currentRole.value == UserRole.ORGANIZER
            val rootDestId = if (isOrg) R.id.organizerDashboardFragment else R.id.homeFragment

            val navOptions = NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setRestoreState(true)
                .setPopUpTo(rootDestId, inclusive = false, saveState = true)
                .setEnterAnim(R.anim.fade_in)
                .setExitAnim(R.anim.fade_out)
                .build()

            navController.navigate(targetId, null, navOptions)
            true
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.splashFragment,
                R.id.loginFragment,
                R.id.registerFragment,
                R.id.resetPasswordFragment -> {
                    binding.bottomNav.visibility = View.GONE
                }
                R.id.homeFragment,
                R.id.searchFilterFragment,
                R.id.myEventsFragment,
                R.id.smartMatchFragment,
                R.id.profileFragment,
                R.id.organizerDashboardFragment,
                R.id.organizerScannerFragment,
                R.id.organizerQuestEditorFragment -> {
                    binding.bottomNav.visibility = View.VISIBLE
                    val isOrg = SessionManager.currentRole.value == UserRole.ORGANIZER
                    val expectedMenuId = when (destination.id) {
                        R.id.homeFragment -> if (isOrg) R.id.nav_org_events else R.id.nav_home
                        R.id.searchFilterFragment -> R.id.nav_explore
                        R.id.myEventsFragment -> R.id.nav_my_events
                        R.id.smartMatchFragment -> R.id.nav_networking
                        R.id.profileFragment -> if (isOrg) R.id.nav_org_profile else R.id.nav_profile
                        R.id.organizerDashboardFragment -> R.id.nav_org_overview
                        R.id.organizerScannerFragment -> R.id.nav_org_scan
                        R.id.organizerQuestEditorFragment -> R.id.nav_org_quests
                        else -> null
                    }
                    expectedMenuId?.let { id ->
                        isSyncingBottomNav = true
                        binding.bottomNav.menu.findItem(id)?.isChecked = true
                        isSyncingBottomNav = false
                    }
                }
                else -> {
                    // Ẩn thanh bottom nav trên các màn chi tiết sâu
                    binding.bottomNav.visibility = View.GONE
                }
            }
            binding.mainRoot.requestApplyInsets()
        }
    }

    private fun observeSession() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    SessionManager.currentRole.collect { role ->
                        if (inflatedMenuRole != role) {
                            inflatedMenuRole = role
                            if (role == UserRole.ORGANIZER) {
                                binding.bottomNav.menu.clear()
                                binding.bottomNav.inflateMenu(R.menu.menu_bottom_nav_organizer)
                            } else {
                                binding.bottomNav.menu.clear()
                                binding.bottomNav.inflateMenu(R.menu.menu_bottom_nav_attendee)
                            }
                        }
                    }
                }
                launch {
                    SessionManager.isLoggedIn.collect { loggedIn ->
                        if (loggedIn) {
                            FcmTokenManager.syncCurrentTokenAsync()
                        }
                    }
                }
            }
        }
    }
}
