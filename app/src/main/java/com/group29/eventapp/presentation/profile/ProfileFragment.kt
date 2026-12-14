package com.group29.eventapp.presentation.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.view.children
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.Chip
import com.group29.eventapp.R
import com.group29.eventapp.common.ButtonLoadingHelper
import com.group29.eventapp.common.ChatThemePrefs
import com.group29.eventapp.common.EventVisualHelper
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.common.UserRole
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.UpdateInterestsRequestDto
import com.group29.eventapp.data.remote.UpdateProfileRequestDto
import com.group29.eventapp.databinding.FragmentProfileBinding
import com.group29.eventapp.di.ServiceLocator
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private var currentCompany: String? = null
    private var currentBio: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRoleView()
        bindProfileHeroHeader(
            SessionManager.currentUserName.value.ifBlank { "Thành viên" },
            SessionManager.currentUserEmail.value,
            null
        )
        setupSimulationSwitch()
        setupThemeAndAccentSettings()
        setupReduceMotionSwitch()
        setupCustomInterestInput()
        setupActions()
        loadProfileFromBackend()
    }

    private fun bindProfileHeroHeader(fullName: String, email: String, jobTitle: String?) {
        binding.tvProfileAvatarInitials.text = EventVisualHelper.buildInitials(fullName)
        binding.tvProfileHeroName.text = fullName.ifBlank { "Thành viên" }
        binding.tvProfileHeroSubtitle.text = jobTitle?.takeIf { it.isNotBlank() } ?: email
    }

    private fun loadProfileFromBackend() {
        binding.etEmail.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                val res = ApiClient.apiService.getProfile()
                if (res.isSuccessful && res.body() != null) {
                    val p = res.body()!!
                    currentCompany = p.company
                    currentBio = p.bio
                    binding.etFullName.setText(p.fullName)
                    binding.etEmail.setText(p.email)
                    binding.etTitle.setText(p.jobTitle ?: "")
                    bindProfileHeroHeader(p.fullName, p.email, p.jobTitle)
                    binding.tvProfileStatInterests.text = p.interests.size.toString()
                    SessionManager.setAuthenticatedSession(p.id, p.fullName, p.email, p.role)
                    setupRoleView()

                    if (p.interests.isNotEmpty()) {
                        val existingChips = binding.chipGroupInterests.children.filterIsInstance<Chip>().toList()
                        existingChips.forEach { it.isChecked = false }
                        p.interests.forEach { savedInterest ->
                            val clean = savedInterest.trim()
                            if (clean.isBlank()) return@forEach
                            val matched = existingChips.firstOrNull { chip ->
                                val label = chip.text.toString().lowercase()
                                val target = clean.lowercase()
                                label == target || label.contains(target) || target.contains(label)
                            }
                            if (matched != null) {
                                matched.isChecked = true
                            } else {
                                addCustomInterestChip(clean, checked = true)
                            }
                        }
                        updateInterestCountBadge()
                    }
                }
            }
            runCatching {
                val regRes = ApiClient.apiService.getMyEvents()
                if (regRes.isSuccessful && regRes.body() != null && _binding != null) {
                    val myEvents = regRes.body()!!
                    val activeCount = myEvents.upcoming.size + myEvents.attended.size
                    MotionHelper.animateCountUp(binding.tvProfileStatEvents, 0, activeCount)
                }
            }
            runCatching {
                val capRes = ApiClient.apiService.getCapsules()
                if (capRes.isSuccessful && capRes.body() != null && _binding != null) {
                    MotionHelper.animateCountUp(binding.tvProfileStatCapsules, 0, capRes.body()!!.size)
                }
            }
        }
    }

    private fun setupThemeAndAccentSettings() {
        val ctx = requireContext()
        when (ChatThemePrefs.getThemeMode(ctx).uppercase()) {
            "DARK" -> binding.chipThemeDark.isChecked = true
            "SYSTEM" -> binding.chipThemeSystem.isChecked = true
            else -> binding.chipThemeLight.isChecked = true
        }
        binding.chipThemeLight.setOnClickListener { ChatThemePrefs.setThemeMode(ctx, "LIGHT") }
        binding.chipThemeDark.setOnClickListener { ChatThemePrefs.setThemeMode(ctx, "DARK") }
        binding.chipThemeSystem.setOnClickListener { ChatThemePrefs.setThemeMode(ctx, "SYSTEM") }

        val currentKey = ChatThemePrefs.getAccentKey(ctx)
        binding.chipGroupAccentColors.removeAllViews()
        ChatThemePrefs.accentPalette.forEach { option ->
            val chip = Chip(ctx).apply {
                id = View.generateViewId()
                text = option.label
                isCheckable = true
                isChecked = option.key == currentKey
                chipMinHeight = 32f * resources.displayMetrics.density
                setEnsureMinTouchTargetSize(false)
                chipStrokeWidth = 2f * resources.displayMetrics.density
                chipStrokeColor = android.content.res.ColorStateList.valueOf(option.colorInt)
                setOnClickListener {
                    ChatThemePrefs.setAccentKey(ctx, option.key)
                    Toast.makeText(ctx, "Đã chọn màu nhấn Chat: ${option.label}", Toast.LENGTH_SHORT).show()
                }
            }
            binding.chipGroupAccentColors.addView(chip)
        }
    }

    private fun setupReduceMotionSwitch() {
        binding.switchReduceMotion.isChecked = SessionManager.reduceMotion.value
        binding.switchReduceMotion.setOnCheckedChangeListener { _, isChecked ->
            SessionManager.setReduceMotion(isChecked)
            val msg = if (isChecked) {
                "Đã bật: Giảm hiệu ứng chuyển động. Giao diện ưu tiên ổn định tối đa."
            } else {
                "Đã tắt: Bật lại đầy đủ hiệu ứng 3D & chuyển cảnh mượt mà."
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupRoleView() {
        val role = SessionManager.currentRole.value
        val roleLabel = if (role == UserRole.ORGANIZER) {
            getString(R.string.role_organizer)
        } else {
            getString(R.string.role_attendee)
        }
        binding.tvCurrentRole.text = roleLabel
        binding.tvProfileRoleBadge.text = roleLabel
    }

    private fun setupCustomInterestInput() {
        binding.btnAddInterest.setOnClickListener {
            addInterestFromInput()
        }
        binding.etCustomInterest.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addInterestFromInput()
                true
            } else {
                false
            }
        }
        binding.chipGroupInterests.children.filterIsInstance<Chip>().forEach { chip ->
            chip.setOnCheckedChangeListener { _, _ -> updateInterestCountBadge() }
        }
    }

    private fun addInterestFromInput() {
        val raw = binding.etCustomInterest.text?.toString()?.trim().orEmpty()
        if (raw.isBlank()) {
            binding.tilCustomInterest.error = "Nhập sở thích cần thêm"
            return
        }
        binding.tilCustomInterest.error = null

        val existing = binding.chipGroupInterests.children
            .filterIsInstance<Chip>()
            .firstOrNull { it.text.toString().equals(raw, ignoreCase = true) }

        if (existing != null) {
            existing.isChecked = true
            Toast.makeText(requireContext(), "Đã chọn sở thích \"$raw\"", Toast.LENGTH_SHORT).show()
        } else {
            addCustomInterestChip(raw, checked = true)
        }
        binding.etCustomInterest.setText("")
        updateInterestCountBadge()
    }

    private fun addCustomInterestChip(label: String, checked: Boolean) {
        val chip = Chip(requireContext()).apply {
            text = label
            isCheckable = true
            isChecked = checked
            isCloseIconVisible = true
            setOnCloseIconClickListener {
                binding.chipGroupInterests.removeView(this)
                updateInterestCountBadge()
            }
            setOnCheckedChangeListener { _, _ -> updateInterestCountBadge() }
        }
        binding.chipGroupInterests.addView(chip)
    }

    private fun updateInterestCountBadge() {
        val count = binding.chipGroupInterests.children
            .filterIsInstance<Chip>()
            .count { it.isChecked }
        binding.tvProfileStatInterests.text = count.toString()
    }

    private fun setupSimulationSwitch() {
        binding.switchSimulateNetwork.isChecked = SessionManager.simulateNetworkError.value
        binding.switchSimulateNetwork.setOnCheckedChangeListener { _, isChecked ->
            SessionManager.setSimulateNetworkError(isChecked)
            val msg = if (isChecked) {
                "Đã bật: Giả lập lỗi mạng! Các tác vụ tải dữ liệu sẽ báo lỗi kết nối."
            } else {
                "Đã tắt: Giả lập lỗi mạng. Hệ thống hoạt động bình thường."
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupActions() {
        MotionHelper.applyPressFeedback(binding.btnSaveProfile)
        MotionHelper.applyPressFeedback(binding.btnLogout)

        binding.btnSaveProfile.setOnClickListener {
            val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
            val jobTitle = binding.etTitle.text?.toString()?.trim()
            if (fullName.isEmpty()) {
                binding.tilFullName.error = getString(R.string.val_field_required)
                return@setOnClickListener
            }
            binding.tilFullName.error = null
            ButtonLoadingHelper.showLoading(binding.btnSaveProfile, "Đang lưu...")

            val selectedInterests = binding.chipGroupInterests.children
                .filterIsInstance<Chip>()
                .filter { it.isChecked }
                .map { it.text.toString() }
                .toList()

            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val profileRes = ApiClient.apiService.updateProfile(
                        UpdateProfileRequestDto(
                            fullName = fullName,
                            company = currentCompany,
                            jobTitle = jobTitle,
                            bio = currentBio
                        )
                    )
                    ApiClient.apiService.updateInterests(
                        UpdateInterestsRequestDto(interests = selectedInterests)
                    )
                    ButtonLoadingHelper.hideLoading(binding.btnSaveProfile)
                    if (profileRes.isSuccessful && profileRes.body() != null) {
                        val updated = profileRes.body()!!
                        MotionHelper.popCelebration(binding.tvProfileAvatarInitials)
                        bindProfileHeroHeader(updated.fullName, updated.email, updated.jobTitle)
                        binding.tvProfileStatInterests.text = selectedInterests.size.toString()
                        SessionManager.setAuthenticatedSession(
                            updated.id,
                            updated.fullName,
                            updated.email,
                            updated.role
                        )
                        Toast.makeText(requireContext(), getString(R.string.profile_saved_success), Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            ApiClient.extractErrorMessage(profileRes, "Lưu hồ sơ thất bại"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } catch (e: Exception) {
                    ButtonLoadingHelper.hideLoading(binding.btnSaveProfile)
                    Toast.makeText(requireContext(), e.message ?: "Lỗi kết nối máy chủ", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnLogout.setOnClickListener {
            binding.btnLogout.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                ServiceLocator.authRemoteRepository.logout()
                binding.btnLogout.isEnabled = true
                val options = NavOptions.Builder()
                    .setPopUpTo(R.id.nav_graph, inclusive = true)
                    .build()
                findNavController().navigate(R.id.loginFragment, null, options)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
