package com.group29.eventapp.presentation.networking

import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.group29.eventapp.R
import com.group29.eventapp.common.ChatThemePrefs
import com.group29.eventapp.common.EventVisualHelper
import com.group29.eventapp.data.model.NetworkingMatchModel
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.ChatRoomSummaryDto
import com.group29.eventapp.data.remote.CreateGroupChatRequestDto
import com.group29.eventapp.data.remote.OpenDirectChatRequestDto
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.data.remote.RespondConnectionInvitationRequestDto
import com.group29.eventapp.data.remote.SendConnectionInvitationRequestDto
import com.group29.eventapp.data.remote.UpdatePrivacyRequestDto
import com.group29.eventapp.data.remote.UpdateRoomPreferencesRequestDto
import com.group29.eventapp.databinding.FragmentSmartMatchBinding
import com.group29.eventapp.presentation.networking.adapter.ChatRoomListAdapter
import com.group29.eventapp.presentation.networking.adapter.InvitationAdapter
import com.group29.eventapp.presentation.networking.adapter.SmartMatchAdapter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SmartMatchFragment : Fragment() {

    private var _binding: FragmentSmartMatchBinding? = null
    private val binding get() = _binding!!

    private lateinit var matchAdapter: SmartMatchAdapter
    private lateinit var invitationAdapter: InvitationAdapter
    private lateinit var chatRoomAdapter: ChatRoomListAdapter

    private var currentTabIndex = 0
    private var chatSubFilter: String = "ALL" // ALL | DIRECT | GROUP
    private var currentQuery: String = ""
    private var selectedInterest: String? = null
    private var searchJob: Job? = null

    private var discoveredPeople: List<NetworkingMatchModel> = emptyList()
    private var pendingInvitations: List<NetworkingMatchModel> = emptyList()
    private var chatRooms: List<ChatRoomSummaryDto> = emptyList()
    private var acceptedConnections: List<NetworkingMatchModel> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSmartMatchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupAdapters()
        setupSearchAndInterestFilters()
        setupTabs()
        setupPrivacySwitch()
        setupCreateGroupFab()

        binding.swipeRefresh.setOnRefreshListener {
            refreshAllTabs()
            binding.swipeRefresh.isRefreshing = false
        }

        binding.layoutError.btnRetry.setOnClickListener {
            refreshAllTabs()
        }

        loadProfileInterestsForFilter()
        refreshAllTabs()
    }

    override fun onResume() {
        super.onResume()
        refreshAllTabs()
    }

    private fun setupAdapters() {
        matchAdapter = SmartMatchAdapter(
            onSendInviteClick = { match -> sendConnectionInvite(match) },
            onMessageClick = { match -> openDirectChatWith(match.user.id, match.user.name) }
        )

        invitationAdapter = InvitationAdapter(
            onAcceptClick = { match -> respondInvitation(match, accepted = true) },
            onDeclineClick = { match -> respondInvitation(match, accepted = false) }
        )

        chatRoomAdapter = ChatRoomListAdapter(
            onRoomClick = { room -> navigateToChatRoom(room.id, room.title, room.roomType) },
            onRoomLongClick = { room -> showRoomQuickActionsDialog(room) }
        )

        binding.rvMatches.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = matchAdapter
        }
    }

    private fun setupSearchAndInterestFilters() {
        binding.etSearchPeople.doAfterTextChanged { text ->
            currentQuery = text?.toString()?.trim().orEmpty()
            searchJob?.cancel()
            searchJob = viewLifecycleOwner.lifecycleScope.launch {
                delay(280)
                if (currentTabIndex == 0) {
                    loadDiscoverPeople()
                } else if (currentTabIndex == 2) {
                    renderChatRooms()
                }
            }
        }

        binding.etSearchPeople.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (currentTabIndex == 0) loadDiscoverPeople() else renderChatRooms()
                true
            } else false
        }

        binding.chipChatAll.setOnClickListener { chatSubFilter = "ALL"; renderChatRooms() }
        binding.chipChatDirect.setOnClickListener { chatSubFilter = "DIRECT"; renderChatRooms() }
        binding.chipChatGroups.setOnClickListener { chatSubFilter = "GROUP"; renderChatRooms() }
    }

    private fun loadProfileInterestsForFilter() {
        viewLifecycleOwner.lifecycleScope.launch {
            val profileInterests = runCatching {
                val res = ApiClient.apiService.getProfile()
                if (res.isSuccessful) res.body()?.interests.orEmpty() else emptyList()
            }.getOrDefault(emptyList())

            if (!isAdded || _binding == null) return@launch

            val chipLabels = mutableListOf("Tất cả")
            profileInterests.forEach { if (it.isNotBlank() && !chipLabels.contains(it)) chipLabels.add(it) }
            if (chipLabels.size == 1) {
                chipLabels.addAll(listOf("AI/ML", "Android", "Cloud Computing", "UX/UI", "Khởi nghiệp"))
            }

            binding.chipGroupInterestFilter.removeAllViews()
            chipLabels.forEachIndexed { idx, label ->
                val chip = Chip(requireContext()).apply {
                    id = View.generateViewId()
                    text = label
                    isCheckable = true
                    isChecked = idx == 0
                    chipMinHeight = 32f * resources.displayMetrics.density
                    setEnsureMinTouchTargetSize(false)
                    setOnClickListener {
                        selectedInterest = if (label == "Tất cả") null else label
                        if (currentTabIndex != 0) {
                            binding.tabLayoutMatch.getTabAt(0)?.select()
                        }
                        loadDiscoverPeople()
                    }
                }
                binding.chipGroupInterestFilter.addView(chip)
            }
        }
    }

    private fun setupTabs() {
        binding.tabLayoutMatch.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                currentTabIndex = tab?.position ?: 0
                updateUiForCurrentTab()
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })
    }

    private fun updateUiForCurrentTab() {
        when (currentTabIndex) {
            0 -> {
                binding.scrollInterestFilters.visibility = View.VISIBLE
                binding.layoutChatHeaderExtras.visibility = View.GONE
                binding.tilSearchPeople.hint = "Tìm theo tên, Gmail hoặc sở thích..."
                binding.fabCreateGroup.visibility = View.GONE
                binding.rvMatches.adapter = matchAdapter
                renderDiscoverPeople()
            }
            1 -> {
                binding.scrollInterestFilters.visibility = View.GONE
                binding.layoutChatHeaderExtras.visibility = View.GONE
                binding.fabCreateGroup.visibility = View.GONE
                binding.rvMatches.adapter = invitationAdapter
                renderInvitations()
            }
            2 -> {
                binding.scrollInterestFilters.visibility = View.GONE
                binding.layoutChatHeaderExtras.visibility = View.VISIBLE
                binding.tilSearchPeople.hint = "Tìm cuộc trò chuyện, mã #xxxxxx hoặc tên nhóm..."
                binding.fabCreateGroup.visibility = View.VISIBLE
                binding.rvMatches.adapter = chatRoomAdapter
                renderOnlineStrip()
                renderChatRooms()
            }
        }
    }

    private fun setupPrivacySwitch() {
        binding.switchPrivacy.setOnCheckedChangeListener { _, isChecked ->
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching {
                    ApiClient.apiService.updatePrivacy(
                        UpdatePrivacyRequestDto(
                            isProfileSearchable = isChecked,
                            allowSmartMatch = isChecked
                        )
                    )
                }
            }
            val msg = if (isChecked) {
                "Hồ sơ của bạn hiện đang hiển thị để mọi người tìm kiếm & kết nối"
            } else {
                "Hồ sơ của bạn đã ẩn khỏi danh sách gợi ý"
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupCreateGroupFab() {
        binding.fabCreateGroup.setOnClickListener {
            showCreateGroupDialog()
        }
    }

    private fun refreshAllTabs() {
        loadDiscoverPeople()
        loadInvitations()
        loadChatRooms()
        loadConnectionsForOnlineStrip()
    }

    private fun loadConnectionsForOnlineStrip() {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                val res = ApiClient.apiService.getAcceptedConnections()
                if (isAdded && _binding != null && res.isSuccessful && res.body() != null) {
                    acceptedConnections = res.body()!!.map { it.toModel() }
                    if (currentTabIndex == 2) renderOnlineStrip()
                }
            }
        }
    }

    private fun renderOnlineStrip() {
        val ctx = context ?: return
        val dp = resources.displayMetrics.density
        binding.containerOnlineStrip.removeAllViews()
        if (acceptedConnections.isEmpty()) {
            binding.scrollOnlineStrip.visibility = View.GONE
            return
        }
        binding.scrollOnlineStrip.visibility = View.VISIBLE
        val accent = ChatThemePrefs.getAccentColor(ctx)
        acceptedConnections.forEach { conn ->
            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding((6 * dp).toInt(), (2 * dp).toInt(), (10 * dp).toInt(), (2 * dp).toInt())
                setOnClickListener { openDirectChatWith(conn.user.id, conn.user.name) }
            }
            val avatarWrap = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams((44 * dp).toInt(), (44 * dp).toInt())
            }
            val tvAvatar = TextView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams((42 * dp).toInt(), (42 * dp).toInt())
                setBackgroundResource(R.drawable.bg_avatar_circle)
                backgroundTintList = ColorStateList.valueOf(accent)
                gravity = Gravity.CENTER
                text = EventVisualHelper.buildInitials(conn.user.name)
                setTextColor(ContextCompat.getColor(ctx, R.color.white))
                textSize = 13f
            }
            val dot = View(ctx).apply {
                layoutParams = FrameLayout.LayoutParams((11 * dp).toInt(), (11 * dp).toInt(), Gravity.BOTTOM or Gravity.END)
                setBackgroundResource(R.drawable.bg_icon_circle_success)
            }
            avatarWrap.addView(tvAvatar)
            avatarWrap.addView(dot)
            val tvName = TextView(ctx).apply {
                text = conn.user.name.split(" ").lastOrNull() ?: conn.user.name
                textSize = 11f
                maxLines = 1
                setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_variant))
                setPadding(0, (2 * dp).toInt(), 0, 0)
            }
            col.addView(avatarWrap)
            col.addView(tvName)
            binding.containerOnlineStrip.addView(col)
        }
    }

    private fun showRoomQuickActionsDialog(room: ChatRoomSummaryDto) {
        val actions = arrayOf(
            if (room.isPinned) "Bỏ ghim hội thoại" else "Ghim hội thoại lên đầu",
            if (room.isMuted) "Bật lại thông báo (Unmute)" else "Tắt chuông thông báo (Mute)",
            "Đặt biệt danh hội thoại",
            "Xóa lịch sử trò chuyện"
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(room.title)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> updateRoomPref(room.id, UpdateRoomPreferencesRequestDto(isPinned = !room.isPinned))
                    1 -> updateRoomPref(room.id, UpdateRoomPreferencesRequestDto(isMuted = !room.isMuted))
                    2 -> showNicknameDialog(room)
                    3 -> confirmClearHistory(room)
                }
            }
            .show()
    }

    private fun updateRoomPref(roomId: String, req: UpdateRoomPreferencesRequestDto) {
        viewLifecycleOwner.lifecycleScope.launch {
            val res = ApiClient.apiService.updateChatRoomPreferences(roomId, req)
            if (isAdded && res.isSuccessful) {
                Toast.makeText(requireContext(), "Đã cập nhật tùy chọn hội thoại", Toast.LENGTH_SHORT).show()
                loadChatRooms()
            }
        }
    }

    private fun showNicknameDialog(room: ChatRoomSummaryDto) {
        val ctx = requireContext()
        val et = TextInputEditText(ctx).apply {
            hint = "Nhập biệt danh (để trống để dùng tên gốc)"
            setText(room.nickname.orEmpty())
        }
        val wrap = LinearLayout(ctx).apply {
            setPadding(48, 24, 48, 8)
            addView(et, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Đặt biệt danh cho ${room.title}")
            .setView(wrap)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                updateRoomPref(room.id, UpdateRoomPreferencesRequestDto(nickname = et.text?.toString().orEmpty()))
            }
            .show()
    }

    private fun confirmClearHistory(room: ChatRoomSummaryDto) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Xóa lịch sử trò chuyện?")
            .setMessage("Chỉ ẩn toàn bộ tin nhắn cũ trên tài khoản của bạn trong \"${room.title}\".")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val res = ApiClient.apiService.clearChatHistory(room.id)
                    if (isAdded && res.isSuccessful) {
                        Toast.makeText(requireContext(), "Đã xóa lịch sử trò chuyện", Toast.LENGTH_SHORT).show()
                        loadChatRooms()
                    }
                }
            }
            .show()
    }

    private fun loadDiscoverPeople() {
        if (currentTabIndex == 0) showLoading()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.discoverPeople(
                    query = currentQuery.takeIf { it.isNotBlank() },
                    interest = selectedInterest
                )
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful && res.body() != null) {
                    discoveredPeople = res.body()!!.map { it.toModel() }
                    if (currentTabIndex == 0) renderDiscoverPeople()
                } else if (currentTabIndex == 0) {
                    showError(ApiClient.extractErrorMessage(res, "Không thể tải danh sách kết nối."))
                }
            } catch (ex: Exception) {
                if (isAdded && _binding != null && currentTabIndex == 0) {
                    showError("Lỗi kết nối máy chủ.")
                }
            }
        }
    }

    private fun loadInvitations() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.getPendingInvitations()
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful && res.body() != null) {
                    pendingInvitations = res.body()!!.map { it.toModel() }
                    binding.tabLayoutMatch.getTabAt(1)?.text = if (pendingInvitations.isNotEmpty()) {
                        "Lời mời (${pendingInvitations.size})"
                    } else "Lời mời"
                    if (currentTabIndex == 1) renderInvitations()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun loadChatRooms() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.getChatRooms()
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful && res.body() != null) {
                    chatRooms = res.body()!!
                    val totalUnread = chatRooms.sumOf { it.unreadCount }
                    binding.tabLayoutMatch.getTabAt(2)?.text = if (totalUnread > 0) {
                        "Tin nhắn ($totalUnread)"
                    } else "Tin nhắn"
                    if (currentTabIndex == 2) renderChatRooms()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun renderDiscoverPeople() {
        if (discoveredPeople.isEmpty()) {
            showEmpty("Không tìm thấy thành viên nào khớp từ khóa hoặc sở thích đang chọn.")
        } else {
            showContent()
            matchAdapter.submitList(discoveredPeople)
        }
    }

    private fun renderInvitations() {
        if (pendingInvitations.isEmpty()) {
            showEmpty("Bạn chưa có lời mời kết nối nào đang chờ phản hồi.")
        } else {
            showContent()
            invitationAdapter.submitList(pendingInvitations)
        }
    }

    private fun renderChatRooms() {
        val bySubTab = when (chatSubFilter) {
            "DIRECT" -> chatRooms.filter { it.roomType.equals("DIRECT", ignoreCase = true) }
            "GROUP" -> chatRooms.filter { it.roomType.equals("GROUP", ignoreCase = true) }
            else -> chatRooms
        }
        val filtered = if (currentQuery.isBlank()) {
            bySubTab
        } else {
            val q = ChatThemePrefs.stripAccents(currentQuery)
            bySubTab.filter {
                ChatThemePrefs.stripAccents(it.title).contains(q) ||
                    ChatThemePrefs.stripAccents(it.lastMessagePreview).contains(q) ||
                    (it.roomCode?.lowercase()?.contains(currentQuery.lowercase()) == true) ||
                    (it.otherUserEmail?.lowercase()?.contains(currentQuery.lowercase()) == true)
            }
        }
        if (filtered.isEmpty()) {
            showEmpty("Chưa có cuộc trò chuyện nào trong mục này. Hãy kết nối bạn bè ở tab Khám phá hoặc bấm 'Tạo nhóm chat'!")
        } else {
            showContent()
            chatRoomAdapter.submitList(filtered)
        }
    }

    private fun sendConnectionInvite(match: NetworkingMatchModel) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.sendInvitation(
                    SendConnectionInvitationRequestDto(
                        eventId = match.user.eventId.takeIf { it.isNotBlank() },
                        targetUserId = match.user.id
                    )
                )
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful) {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.msg_invitation_sent, match.user.name),
                        Toast.LENGTH_SHORT
                    ).show()
                    refreshAllTabs()
                } else {
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(res, "Không thể gửi lời mời kết nối."),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi kết nối máy chủ.", Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun respondInvitation(match: NetworkingMatchModel, accepted: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.respondToInvitation(
                    match.user.id,
                    RespondConnectionInvitationRequestDto(accepted = accepted)
                )
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful) {
                    val msg = if (accepted) {
                        "Đã kết nối với ${match.user.name}! Hai bạn có thể nhắn tin ngay."
                    } else {
                        getString(R.string.msg_invitation_declined)
                    }
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    refreshAllTabs()
                    if (accepted) {
                        openDirectChatWith(match.user.id, match.user.name)
                    }
                } else {
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(res, "Không thể phản hồi lời mời."),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun openDirectChatWith(targetUserId: String, targetName: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.openDirectChat(OpenDirectChatRequestDto(targetUserId))
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful && res.body() != null) {
                    val room = res.body()!!
                    navigateToChatRoom(room.id, room.title.ifBlank { targetName }, room.roomType)
                } else {
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(res, "Không thể mở cuộc trò chuyện."),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi kết nối máy chủ.", Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showCreateGroupDialog() {
        viewLifecycleOwner.lifecycleScope.launch {
            val connections = runCatching {
                val res = ApiClient.apiService.getAcceptedConnections()
                if (res.isSuccessful) res.body().orEmpty() else emptyList()
            }.getOrDefault(emptyList())

            if (!isAdded || _binding == null) return@launch

            if (connections.isEmpty()) {
                Snackbar.make(
                    binding.root,
                    "Bạn cần kết nối (chấp nhận lời mời) với ít nhất 1 người trước khi tạo nhóm chat.",
                    Snackbar.LENGTH_LONG
                ).show()
                return@launch
            }

            val ctx = requireContext()
            val dp = resources.displayMetrics.density
            val container = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((20 * dp).toInt(), (12 * dp).toInt(), (20 * dp).toInt(), (8 * dp).toInt())
            }

            val tilName = TextInputLayout(ctx).apply {
                hint = "Tên nhóm chat *"
                boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            }
            val etGroupName = TextInputEditText(tilName.context).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
            tilName.addView(etGroupName)
            container.addView(tilName)

            val labelMembers = TextView(ctx).apply {
                text = "Chọn thành viên từ danh sách đã kết nối (${connections.size}):"
                setPadding(0, (12 * dp).toInt(), 0, (4 * dp).toInt())
                textSize = 13f
            }
            container.addView(labelMembers)

            val selectedIds = mutableSetOf<String>()
            val listLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            connections.forEach { conn ->
                val cb = CheckBox(ctx).apply {
                    val emailStr = conn.user.email?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    text = "${conn.user.name}$emailStr"
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selectedIds.add(conn.user.id) else selectedIds.remove(conn.user.id)
                    }
                }
                listLayout.addView(cb)
            }
            val scroll = ScrollView(ctx).apply {
                addView(listLayout)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (220 * dp).toInt()
                )
            }
            container.addView(scroll)

            MaterialAlertDialogBuilder(ctx)
                .setTitle("Tạo nhóm trò chuyện mới")
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Tạo nhóm") { _, _ ->
                    val name = etGroupName.text?.toString()?.trim().orEmpty()
                    if (name.length < 2) {
                        Toast.makeText(ctx, "Vui lòng nhập tên nhóm (ít nhất 2 ký tự)", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    if (selectedIds.isEmpty()) {
                        Toast.makeText(ctx, "Vui lòng chọn ít nhất 1 thành viên", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    createGroupOnServer(name, selectedIds.toList())
                }
                .show()
        }
    }

    private fun createGroupOnServer(name: String, memberIds: List<String>) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.createGroupChat(
                    CreateGroupChatRequestDto(name = name, memberIds = memberIds)
                )
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful && res.body() != null) {
                    val room = res.body()!!
                    Toast.makeText(requireContext(), "Đã tạo nhóm \"$name\" thành công!", Toast.LENGTH_SHORT).show()
                    loadChatRooms()
                    navigateToChatRoom(room.id, room.title, room.roomType)
                } else {
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(res, "Không thể tạo nhóm chat."),
                        Snackbar.LENGTH_LONG
                    ).show()
                }
            } catch (_: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi kết nối máy chủ.", Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun navigateToChatRoom(roomId: String, roomTitle: String, roomType: String) {
        findNavController().navigate(
            R.id.chatRoomFragment,
            bundleOf(
                "roomId" to roomId,
                "roomTitle" to roomTitle,
                "roomType" to roomType
            )
        )
    }

    private fun showLoading() {
        binding.layoutLoading.root.visibility = View.VISIBLE
        binding.layoutEmpty.root.visibility = View.GONE
        binding.layoutError.root.visibility = View.GONE
        binding.rvMatches.visibility = View.GONE
    }

    private fun showContent() {
        binding.layoutLoading.root.visibility = View.GONE
        binding.layoutEmpty.root.visibility = View.GONE
        binding.layoutError.root.visibility = View.GONE
        binding.rvMatches.visibility = View.VISIBLE
    }

    private fun showEmpty(message: String) {
        binding.layoutLoading.root.visibility = View.GONE
        binding.layoutEmpty.root.visibility = View.VISIBLE
        binding.layoutError.root.visibility = View.GONE
        binding.rvMatches.visibility = View.GONE
        binding.layoutEmpty.tvEmptyMessage.text = message
    }

    private fun showError(message: String) {
        binding.layoutLoading.root.visibility = View.GONE
        binding.layoutEmpty.root.visibility = View.GONE
        binding.layoutError.root.visibility = View.VISIBLE
        binding.rvMatches.visibility = View.GONE
        binding.layoutError.tvErrorMessage.text = message
    }

    override fun onDestroyView() {
        super.onDestroyView()
        searchJob?.cancel()
        _binding = null
    }
}
