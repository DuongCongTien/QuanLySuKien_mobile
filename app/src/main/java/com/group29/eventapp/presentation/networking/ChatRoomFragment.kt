package com.group29.eventapp.presentation.networking

import android.Manifest
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.CheckBox
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.group29.eventapp.R
import com.group29.eventapp.common.ChatThemePrefs
import com.group29.eventapp.common.EventVisualHelper
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.common.VoiceRecorderHelper
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.ChatRoomSummaryDto
import com.group29.eventapp.data.remote.CreateGroupChatRequestDto
import com.group29.eventapp.data.remote.DirectChatMessageDto
import com.group29.eventapp.data.remote.ForwardMessageRequestDto
import com.group29.eventapp.data.remote.InviteGroupMembersRequestDto
import com.group29.eventapp.data.remote.OpenDirectChatRequestDto
import com.group29.eventapp.data.remote.ReactMessageRequestDto
import com.group29.eventapp.data.remote.SendConnectionInvitationRequestDto
import com.group29.eventapp.data.remote.SendDirectChatMessageRequestDto
import com.group29.eventapp.data.remote.SharedContactDto
import com.group29.eventapp.data.remote.UpdateRoomPreferencesRequestDto
import com.group29.eventapp.databinding.FragmentChatRoomBinding
import com.group29.eventapp.databinding.ItemChatMessageBubbleBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatRoomFragment : Fragment() {

    private var _binding: FragmentChatRoomBinding? = null
    private val binding get() = _binding!!

    private var roomId: String = ""
    private var currentRoom: ChatRoomSummaryDto? = null
    private var allMessages: List<DirectChatMessageDto> = emptyList()
    private var replyTarget: DirectChatMessageDto? = null
    private var selectedTtlSeconds: Int? = null // null | 10 | 30 | 60

    // Accent-free search state with Prev/Next navigation
    private var searchQuery: String = ""
    private var matchedIndices: List<Int> = emptyList()
    private var activeMatchCursor: Int = -1
    private var lastRenderedMessageCount = 0

    // Voice Recording & Playback
    private lateinit var voiceRecorder: VoiceRecorderHelper
    private var recordingTimerJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var playingMessageId: String? = null

    private lateinit var messageAdapter: ChatMessageAdapter

    // 8 Reactions (MultiChat ReactionIcons)
    private val reactionEmojis = listOf("👍", "❤️", "😂", "😮", "😭", "😡", "🎉", "🔥")

    // 32 Stickers chia 3 nhóm chuẩn MultiChat (Biểu cảm 12, Cử chỉ 10, Chúc mừng 10)
    private val stickerExpressions = listOf("😀", "😂", "🥰", "😍", "😎", "🤩", "🤔", "😮", "😢", "😭", "😡", "🤯")
    private val stickerGestures = listOf("👋", "👍", "👎", "👏", "🙌", "🤝", "🙏", "💪", "✌️", "👌")
    private val stickerCelebrate = listOf("🎉", "🎊", "🔥", "❤️", "💯", "🚀", "🏆", "⭐", "🎁", "🎂")

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadAndSendAttachment(uri, fallbackName = "chat_photo.jpg", fallbackMime = "image/jpeg")
    }

    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadAndSendAttachment(uri, fallbackName = "chat_video.mp4", fallbackMime = "video/mp4")
    }

    private val pickFileLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadAndSendAttachment(uri, fallbackName = "attachment.bin", fallbackMime = "application/octet-stream")
    }

    private val recordAudioPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        startVoiceRecordingNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        roomId = arguments?.getString("roomId").orEmpty()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChatRoomBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        voiceRecorder = VoiceRecorderHelper(requireContext())
        binding.tvChatTitle.text = arguments?.getString("roomTitle") ?: "Trò chuyện"
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        applyAccentColor()
        setupMessageList()
        setupSearchBar()
        setupStickerPicker()
        setupComposer()
        setupRoomDetailDrawer()

        loadRoomDetail()
        loadMessages(scrollToBottom = true)
        startRealtimeAndCountdownLoops()
    }

    private fun applyAccentColor() {
        val accent = ChatThemePrefs.getAccentColor(requireContext())
        binding.btnSendMessage.backgroundTintList = ColorStateList.valueOf(accent)
    }

    private fun setupMessageList() {
        messageAdapter = ChatMessageAdapter(
            isGroupRoom = { currentRoom?.roomType.equals("GROUP", ignoreCase = true) },
            accentColorProvider = { ChatThemePrefs.getAccentColor(requireContext()) },
            highlightQueryProvider = { searchQuery },
            playingMsgIdProvider = { playingMessageId },
            onMessageAction = { msg -> showMessageActionSheet(msg) },
            onPhotoClick = { msg -> showImageViewerDialog(msg) },
            onVideoPlay = { msg -> showVideoPlayerDialog(msg) },
            onVoicePlay = { msg -> togglePlayVoice(msg) },
            onDownloadFile = { msg -> downloadMediaToDevice(msg) },
            onContactAction = { contact -> handleContactCardTap(contact) }
        )
        binding.rvChatMessages.apply {
            layoutManager = LinearLayoutManager(requireContext()).apply { stackFromEnd = true }
            adapter = messageAdapter
        }
    }

    // ==================== ACCENT-FREE SEARCH + PREV/NEXT ====================

    private fun setupSearchBar() {
        binding.btnToggleSearch.setOnClickListener {
            val show = binding.layoutSearchBar.visibility != View.VISIBLE
            binding.layoutSearchBar.visibility = if (show) View.VISIBLE else View.GONE
            if (!show) clearSearchState()
            else binding.etSearchInChat.requestFocus()
        }
        binding.btnCloseSearch.setOnClickListener {
            binding.layoutSearchBar.visibility = View.GONE
            clearSearchState()
        }
        binding.etSearchInChat.doAfterTextChanged { text ->
            searchQuery = text?.toString()?.trim().orEmpty()
            recomputeSearchMatches(jumpToLatest = true)
        }
        binding.etSearchInChat.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                jumpSearchMatch(-1)
                true
            } else false
        }
        binding.btnSearchPrev.setOnClickListener { jumpSearchMatch(-1) }
        binding.btnSearchNext.setOnClickListener { jumpSearchMatch(+1) }
    }

    private fun clearSearchState() {
        searchQuery = ""
        matchedIndices = emptyList()
        activeMatchCursor = -1
        binding.etSearchInChat.setText("")
        binding.tvSearchMatchCount.text = ""
        messageAdapter.notifyDataSetChanged()
    }

    private fun recomputeSearchMatches(jumpToLatest: Boolean) {
        if (searchQuery.isBlank()) {
            matchedIndices = emptyList()
            activeMatchCursor = -1
            binding.tvSearchMatchCount.text = ""
            messageAdapter.notifyDataSetChanged()
            return
        }
        val normQ = ChatThemePrefs.stripAccents(searchQuery)
        matchedIndices = allMessages.mapIndexedNotNull { idx, msg ->
            if (msg.isRecalled || msg.isExpired) null
            else {
                val hay = ChatThemePrefs.stripAccents("${msg.content} ${msg.fileName.orEmpty()}")
                if (hay.contains(normQ)) idx else null
            }
        }
        if (matchedIndices.isEmpty()) {
            activeMatchCursor = -1
            binding.tvSearchMatchCount.text = "0/0"
        } else {
            if (jumpToLatest || activeMatchCursor !in matchedIndices.indices) {
                activeMatchCursor = matchedIndices.lastIndex
            }
            binding.tvSearchMatchCount.text = "${activeMatchCursor + 1}/${matchedIndices.size}"
            binding.rvChatMessages.smoothScrollToPosition(matchedIndices[activeMatchCursor])
        }
        messageAdapter.notifyDataSetChanged()
    }

    private fun jumpSearchMatch(delta: Int) {
        if (matchedIndices.isEmpty()) return
        activeMatchCursor = (activeMatchCursor + delta + matchedIndices.size) % matchedIndices.size
        binding.tvSearchMatchCount.text = "${activeMatchCursor + 1}/${matchedIndices.size}"
        binding.rvChatMessages.smoothScrollToPosition(matchedIndices[activeMatchCursor])
    }

    // ==================== 32 STICKERS (3 CATEGORIES) ====================

    private fun setupStickerPicker() {
        fun renderCategory(list: List<String>) {
            val ctx = requireContext()
            val dp = resources.displayMetrics.density
            binding.containerStickers.removeAllViews()
            list.forEach { sticker ->
                val tv = TextView(ctx).apply {
                    text = sticker
                    textSize = 28f
                    setPadding((10 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
                    setOnClickListener {
                        sendMessagePayload(
                            SendDirectChatMessageRequestDto(
                                messageType = "STICKER",
                                content = sticker,
                                replyToMessageId = replyTarget?.id,
                                ttlSeconds = selectedTtlSeconds
                            )
                        )
                        binding.layoutStickerPicker.visibility = View.GONE
                    }
                }
                binding.containerStickers.addView(tv)
            }
        }

        renderCategory(stickerExpressions)
        binding.btnStickerTabExpr.setOnClickListener { renderCategory(stickerExpressions) }
        binding.btnStickerTabGesture.setOnClickListener { renderCategory(stickerGestures) }
        binding.btnStickerTabCelebrate.setOnClickListener { renderCategory(stickerCelebrate) }

        binding.btnToggleSticker.setOnClickListener {
            binding.layoutStickerPicker.visibility =
                if (binding.layoutStickerPicker.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
    }

    // ==================== COMPOSER: ATTACH, TTL, @MENTION, VOICE, SEND ====================

    private fun setupComposer() {
        // Attachment Menu (+)
        binding.btnAttachMenu.setOnClickListener {
            val items = arrayOf(
                "📷 Gửi hình ảnh từ bộ sưu tập",
                "🎬 Gửi video (tối đa 50MB)",
                "📎 Gửi tập tin bất kỳ (kèm SHA-256)",
                "👤 Chia sẻ danh thiếp bạn bè"
            )
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Đính kèm đa phương tiện")
                .setItems(items) { _, which ->
                    when (which) {
                        0 -> pickImageLauncher.launch("image/*")
                        1 -> pickVideoLauncher.launch("video/*")
                        2 -> pickFileLauncher.launch("*/*")
                        3 -> showShareContactCardDialog()
                    }
                }
                .show()
        }

        // TTL Self-Destruct toggle (Tắt -> 10s -> 30s -> 60s -> Tắt)
        binding.btnToggleTtl.setOnClickListener {
            selectedTtlSeconds = when (selectedTtlSeconds) {
                null -> 10
                10 -> 30
                30 -> 60
                else -> null
            }
            binding.btnToggleTtl.text = if (selectedTtlSeconds == null) "⏱" else "⏱${selectedTtlSeconds}s"
            val msg = if (selectedTtlSeconds == null) {
                "Đã tắt chế độ tin nhắn tự hủy"
            } else {
                "Bật tin nhắn tự hủy sau ${selectedTtlSeconds} giây"
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }

        // @mention popup in Group chats
        binding.etMessageInput.doAfterTextChanged { editable ->
            val room = currentRoom
            if (room == null || !room.roomType.equals("GROUP", ignoreCase = true)) {
                binding.layoutMentionPopup.visibility = View.GONE
                return@doAfterTextChanged
            }
            val rawInput = editable?.toString().orEmpty()
            val atIdx = rawInput.lastIndexOf('@')
            if (atIdx >= 0 && (atIdx == 0 || rawInput[atIdx - 1] == ' ')) {
                val filter = ChatThemePrefs.stripAccents(rawInput.substring(atIdx + 1))
                val matchingMembers = room.members.filter {
                    it.userId != SessionManager.currentUserId.value &&
                        (filter.isBlank() || ChatThemePrefs.stripAccents(it.fullName).contains(filter))
                }
                if (matchingMembers.isNotEmpty()) {
                    binding.layoutMentionPopup.visibility = View.VISIBLE
                    binding.containerMentions.removeAllViews()
                    matchingMembers.forEach { member ->
                        val btn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                            text = "@${member.fullName}"
                            textSize = 12f
                            setOnClickListener {
                                val updated = rawInput.substring(0, atIdx) + "@${member.fullName} "
                                binding.etMessageInput.setText(updated)
                                binding.etMessageInput.setSelection(updated.length)
                                binding.layoutMentionPopup.visibility = View.GONE
                            }
                        }
                        binding.containerMentions.addView(btn)
                    }
                } else {
                    binding.layoutMentionPopup.visibility = View.GONE
                }
            } else {
                binding.layoutMentionPopup.visibility = View.GONE
            }
        }

        // Voice Recording button
        binding.btnVoiceRecord.setOnClickListener {
            if (voiceRecorder.isRecording) {
                stopAndSendVoiceRecording()
            } else {
                if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    startVoiceRecordingNow()
                } else {
                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        binding.btnCancelVoice.setOnClickListener {
            voiceRecorder.cancel()
            recordingTimerJob?.cancel()
            binding.layoutVoiceRecording.visibility = View.GONE
            binding.btnVoiceRecord.text = "🎤"
            Toast.makeText(requireContext(), "Đã hủy ghi âm", Toast.LENGTH_SHORT).show()
        }

        binding.btnCancelReply.setOnClickListener {
            replyTarget = null
            binding.layoutReplyPreview.visibility = View.GONE
        }

        // Pinned message banner -> click to scroll to original message
        binding.tvPinnedMessage.setOnClickListener {
            val pinnedId = currentRoom?.pinnedMessage?.id ?: return@setOnClickListener
            val idx = allMessages.indexOfFirst { it.id == pinnedId }
            if (idx >= 0) {
                binding.rvChatMessages.smoothScrollToPosition(idx)
                Toast.makeText(requireContext(), "Đã cuộn tới tin nhắn được ghim", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnUnpinMessage.setOnClickListener {
            val pinnedId = currentRoom?.pinnedMessage?.id ?: return@setOnClickListener
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching { ApiClient.apiService.togglePinChatMessage(pinnedId) }
                loadRoomDetail()
                loadMessages(scrollToBottom = false)
            }
        }

        binding.btnBannerUnblock.setOnClickListener {
            val otherId = currentRoom?.otherUserId ?: return@setOnClickListener
            toggleBlockUser(otherId, currentlyBlocked = true)
        }

        // Send text message (with optimistic SENDING bubble)
        binding.btnSendMessage.setOnClickListener {
            val content = binding.etMessageInput.text?.toString()?.trim().orEmpty()
            if (content.isBlank()) return@setOnClickListener
            binding.etMessageInput.setText("")
            val optimistic = DirectChatMessageDto(
                id = "pending_${System.currentTimeMillis()}",
                roomId = roomId,
                senderId = SessionManager.currentUserId.value,
                senderName = SessionManager.currentUserName.value,
                isMine = true,
                messageType = "TEXT",
                content = content,
                replyToPreview = replyTarget?.let { "${it.senderName}: ${it.content.take(40)}" },
                ttlSeconds = selectedTtlSeconds,
                expiresAtMillis = selectedTtlSeconds?.let { System.currentTimeMillis() + it * 1000L },
                deliveryStatus = "SENDING",
                createdAtMillis = System.currentTimeMillis()
            )
            allMessages = allMessages + optimistic
            messageAdapter.submitList(allMessages) {
                if (_binding != null && allMessages.isNotEmpty()) {
                    binding.rvChatMessages.scrollToPosition(allMessages.lastIndex)
                }
            }
            sendMessagePayload(
                SendDirectChatMessageRequestDto(
                    messageType = "TEXT",
                    content = content,
                    replyToMessageId = replyTarget?.id,
                    ttlSeconds = selectedTtlSeconds
                )
            )
        }
    }

    private fun startVoiceRecordingNow() {
        voiceRecorder.startRecording()
        binding.layoutVoiceRecording.visibility = View.VISIBLE
        binding.btnVoiceRecord.text = "⏹"
        val startMs = System.currentTimeMillis()
        recordingTimerJob?.cancel()
        recordingTimerJob = viewLifecycleOwner.lifecycleScope.launch {
            while (isActive && voiceRecorder.isRecording) {
                val sec = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                binding.tvRecordingTimer.text = "🔴 Đang ghi âm (${sec}s)... Nhấn ⏹ để gửi ngay"
                delay(500)
            }
        }
    }

    private fun stopAndSendVoiceRecording() {
        recordingTimerJob?.cancel()
        binding.layoutVoiceRecording.visibility = View.GONE
        binding.btnVoiceRecord.text = "🎤"
        val recorded = voiceRecorder.stopRecording() ?: return
        Toast.makeText(requireContext(), "Đang gửi tin nhắn thoại (${recorded.durationSeconds}s)...", Toast.LENGTH_SHORT).show()

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val bytes = recorded.file.readBytes()
                val part = MultipartBody.Part.createFormData(
                    "file",
                    recorded.file.name,
                    bytes.toRequestBody(recorded.mimeType.toMediaTypeOrNull())
                )
                val upRes = ApiClient.apiService.uploadChatMedia(part)
                recorded.file.delete()
                if (!isAdded || _binding == null) return@launch
                if (upRes.isSuccessful && upRes.body() != null) {
                    val uploaded = upRes.body()!!
                    sendMessagePayload(
                        SendDirectChatMessageRequestDto(
                            messageType = "VOICE",
                            content = "[Tin nhắn thoại ${recorded.durationSeconds}s]",
                            mediaUrl = uploaded.url,
                            fileName = uploaded.fileName,
                            fileSizeBytes = uploaded.fileSizeBytes,
                            fileSha256 = uploaded.sha256,
                            durationSeconds = recorded.durationSeconds,
                            replyToMessageId = replyTarget?.id,
                            ttlSeconds = selectedTtlSeconds
                        )
                    )
                } else {
                    Snackbar.make(binding.root, "Gửi tin nhắn thoại thất bại.", Snackbar.LENGTH_SHORT).show()
                }
            } catch (ex: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi gửi tin nhắn thoại.", Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ==================== CONVERSATION DETAIL DRAWER (SECTION 7) ====================

    private fun setupRoomDetailDrawer() {
        binding.btnRoomOptions.setOnClickListener {
            showConversationDetailDialog()
        }
    }

    private fun showConversationDetailDialog() {
        val room = currentRoom ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val mediaRes = runCatching { ApiClient.apiService.getChatRoomMedia(roomId) }.getOrNull()
            if (!isAdded || _binding == null) return@launch
            val mediaItems = mediaRes?.body()?.media.orEmpty()
            val fileItems = mediaRes?.body()?.files.orEmpty()

            val ctx = requireContext()
            val dp = resources.displayMetrics.density
            val root = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((18 * dp).toInt(), (12 * dp).toInt(), (18 * dp).toInt(), (12 * dp).toInt())
            }

            // Header Info
            val tvInfo = TextView(ctx).apply {
                val isGroup = room.roomType.equals("GROUP", ignoreCase = true)
                text = if (isGroup) {
                    "${room.title}\nMã nhóm: ${room.roomCode ?: ""} • ${room.memberCount} thành viên"
                } else {
                    "${room.title}\n${room.otherUserEmail ?: room.subtitle}"
                }
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(ctx, R.color.on_surface))
            }
            root.addView(tvInfo)

            // 3 Quick Buttons: Pin | Mute | Search
            val quickRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (12 * dp).toInt(), 0, (8 * dp).toInt())
            }
            var dialogRef: androidx.appcompat.app.AlertDialog? = null

            fun addQuickBtn(label: String, onClick: () -> Unit) {
                val btn = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = label
                    textSize = 11f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = (4 * dp).toInt()
                    }
                    setOnClickListener {
                        dialogRef?.dismiss()
                        onClick()
                    }
                }
                quickRow.addView(btn)
            }

            addQuickBtn(if (room.isPinned) "📌 Bỏ ghim" else "📌 Ghim") {
                updateRoomPref(UpdateRoomPreferencesRequestDto(isPinned = !room.isPinned))
            }
            addQuickBtn(if (room.isMuted) "🔔 Bật chuông" else "🔕 Tắt chuông") {
                updateRoomPref(UpdateRoomPreferencesRequestDto(isMuted = !room.isMuted))
            }
            addQuickBtn("🔍 Tìm tin") {
                binding.layoutSearchBar.visibility = View.VISIBLE
                binding.etSearchInChat.requestFocus()
            }
            root.addView(quickRow)

            // Action Buttons List
            fun addActionBtn(label: String, isDanger: Boolean = false, onClick: () -> Unit) {
                val btn = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = label
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    if (isDanger) {
                        setTextColor(ContextCompat.getColor(ctx, R.color.status_error))
                        strokeColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_error))
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = (6 * dp).toInt() }
                    setOnClickListener {
                        dialogRef?.dismiss()
                        onClick()
                    }
                }
                root.addView(btn)
            }

            addActionBtn("✏️ Đổi biệt danh hội thoại") { showNicknameDialog(room) }
            if (room.roomType.equals("GROUP", ignoreCase = true)) {
                addActionBtn("👥 Xem thành viên (${room.memberCount})") { showGroupMembersDialog(room) }
                addActionBtn("➕ Mời thêm bạn bè vào nhóm") { showInviteMembersDialog(room) }
                addActionBtn("🚪 Rời khỏi nhóm", isDanger = true) { confirmLeaveGroup(room) }
            } else {
                addActionBtn("👥 Tạo nhóm mới từ cuộc trò chuyện này") { showCreateGroupFromDirectDialog(room) }
                room.otherUserId?.let { oid ->
                    addActionBtn(
                        if (room.isBlockedByMe) "🔓 Bỏ chặn người dùng này" else "🚫 Chặn người dùng này",
                        isDanger = !room.isBlockedByMe
                    ) { toggleBlockUser(oid, room.isBlockedByMe) }
                }
            }

            // 2-Column Media Grid
            val tvMediaTitle = TextView(ctx).apply {
                text = "Ảnh & Video đã chia sẻ (${mediaItems.size})"
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, (14 * dp).toInt(), 0, (6 * dp).toInt())
            }
            root.addView(tvMediaTitle)

            if (mediaItems.isEmpty()) {
                root.addView(TextView(ctx).apply {
                    text = "Chưa có ảnh hoặc video nào."
                    textSize = 12f
                    setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_variant))
                })
            } else {
                val grid = GridLayout(ctx).apply { columnCount = 2 }
                mediaItems.take(6).forEach { m ->
                    val iv = ImageView(ctx).apply {
                        layoutParams = GridLayout.LayoutParams().apply {
                            width = (128 * dp).toInt()
                            height = (92 * dp).toInt()
                            setMargins((4 * dp).toInt(), (4 * dp).toInt(), (4 * dp).toInt(), (4 * dp).toInt())
                        }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setBackgroundResource(R.drawable.bg_card_placeholder)
                        load(EventVisualHelper.resolveMediaUrl(m.mediaUrl)) { crossfade(true) }
                        setOnClickListener {
                            dialogRef?.dismiss()
                            if (m.messageType == "VIDEO") showVideoPlayerDialog(m) else showImageViewerDialog(m)
                        }
                    }
                    grid.addView(iv)
                }
                root.addView(grid)
            }

            // Shared Files List
            val tvFilesTitle = TextView(ctx).apply {
                text = "Tập tin & Tin nhắn thoại (${fileItems.size})"
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, (14 * dp).toInt(), 0, (6 * dp).toInt())
            }
            root.addView(tvFilesTitle)
            if (fileItems.isEmpty()) {
                root.addView(TextView(ctx).apply {
                    text = "Chưa có tập tin nào."
                    textSize = 12f
                    setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_variant))
                })
            } else {
                fileItems.take(5).forEach { f ->
                    val tvFile = TextView(ctx).apply {
                        text = "📎 ${f.fileName ?: f.content} (${formatBytes(f.fileSizeBytes ?: 0L)})"
                        textSize = 12f
                        setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                        setPadding(0, (4 * dp).toInt(), 0, (4 * dp).toInt())
                        setOnClickListener {
                            dialogRef?.dismiss()
                            if (f.messageType == "VOICE") togglePlayVoice(f) else downloadMediaToDevice(f)
                        }
                    }
                    root.addView(tvFile)
                }
            }

            addActionBtn("🗑 Xóa lịch sử trò chuyện", isDanger = true) { confirmClearHistory() }

            dialogRef = MaterialAlertDialogBuilder(ctx)
                .setTitle("Thông tin hội thoại")
                .setView(ScrollView(ctx).apply { addView(root) })
                .setPositiveButton("Đóng", null)
                .show()
        }
    }

    private fun updateRoomPref(req: UpdateRoomPreferencesRequestDto) {
        viewLifecycleOwner.lifecycleScope.launch {
            val res = ApiClient.apiService.updateChatRoomPreferences(roomId, req)
            if (isAdded && res.isSuccessful) {
                Toast.makeText(requireContext(), "Đã lưu cài đặt hội thoại", Toast.LENGTH_SHORT).show()
                loadRoomDetail()
            }
        }
    }

    private fun showNicknameDialog(room: ChatRoomSummaryDto) {
        val ctx = requireContext()
        val et = TextInputEditText(ctx).apply {
            hint = "Nhập biệt danh (để trống để khôi phục)"
            setText(room.nickname.orEmpty())
        }
        val wrap = LinearLayout(ctx).apply {
            setPadding(48, 24, 48, 8)
            addView(et, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Đổi biệt danh")
            .setView(wrap)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                updateRoomPref(UpdateRoomPreferencesRequestDto(nickname = et.text?.toString().orEmpty()))
            }
            .show()
    }

    private fun confirmClearHistory() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Xóa lịch sử trò chuyện?")
            .setMessage("Toàn bộ tin nhắn cũ trong phòng này sẽ được ẩn khỏi tài khoản của bạn.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val res = ApiClient.apiService.clearChatHistory(roomId)
                    if (isAdded && res.isSuccessful) {
                        allMessages = emptyList()
                        messageAdapter.submitList(emptyList())
                        Toast.makeText(requireContext(), "Đã xóa lịch sử trò chuyện", Toast.LENGTH_SHORT).show()
                        loadRoomDetail()
                    }
                }
            }
            .show()
    }

    private fun showCreateGroupFromDirectDialog(room: ChatRoomSummaryDto) {
        val otherId = room.otherUserId ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val connections = runCatching {
                ApiClient.apiService.getAcceptedConnections().body().orEmpty()
            }.getOrDefault(emptyList())
            if (!isAdded || _binding == null) return@launch

            val ctx = requireContext()
            val dp = resources.displayMetrics.density
            val container = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((20 * dp).toInt(), (12 * dp).toInt(), (20 * dp).toInt(), (8 * dp).toInt())
            }
            val til = TextInputLayout(ctx).apply {
                hint = "Tên nhóm mới *"
                boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            }
            val etName = TextInputEditText(til.context).apply {
                setText("Nhóm cùng ${room.title}")
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
            til.addView(etName)
            container.addView(til)

            val selected = mutableSetOf(otherId)
            connections.forEach { conn ->
                val cb = CheckBox(ctx).apply {
                    text = conn.user.name + (conn.user.email?.let { " ($it)" }.orEmpty())
                    isChecked = conn.user.id == otherId
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selected.add(conn.user.id) else selected.remove(conn.user.id)
                    }
                }
                container.addView(cb)
            }

            MaterialAlertDialogBuilder(ctx)
                .setTitle("Tạo nhóm từ cuộc trò chuyện")
                .setView(ScrollView(ctx).apply { addView(container) })
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Tạo nhóm") { _, _ ->
                    val name = etName.text?.toString()?.trim().orEmpty()
                    if (name.length < 2 || selected.isEmpty()) return@setPositiveButton
                    viewLifecycleOwner.lifecycleScope.launch {
                        val res = ApiClient.apiService.createGroupChat(CreateGroupChatRequestDto(name, selected.toList()))
                        if (isAdded && res.isSuccessful && res.body() != null) {
                            val newRoom = res.body()!!
                            Toast.makeText(ctx, "Đã tạo nhóm ${newRoom.title} (${newRoom.roomCode ?: ""})!", Toast.LENGTH_SHORT).show()
                            findNavController().navigate(
                                R.id.chatRoomFragment,
                                bundleOf("roomId" to newRoom.id, "roomTitle" to newRoom.title, "roomType" to "GROUP")
                            )
                        }
                    }
                }
                .show()
        }
    }

    private fun showGroupMembersDialog(room: ChatRoomSummaryDto) {
        val lines = room.members.map { m ->
            val online = if (m.isOnline) "🟢 Online" else "⚪ Offline"
            val roleTag = if (m.role == "OWNER") " 👑 Trưởng nhóm" else ""
            "${m.fullName}$roleTag — $online\n${m.email}"
        }.toTypedArray()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Thành viên nhóm (${room.members.size}) ${room.roomCode ?: ""}")
            .setItems(lines, null)
            .setPositiveButton("Đóng", null)
            .show()
    }

    private fun showInviteMembersDialog(room: ChatRoomSummaryDto) {
        viewLifecycleOwner.lifecycleScope.launch {
            val connections = runCatching {
                ApiClient.apiService.getAcceptedConnections().body().orEmpty()
            }.getOrDefault(emptyList())
            if (!isAdded || _binding == null) return@launch

            val existingIds = room.members.map { it.userId }.toSet()
            val ctx = requireContext()
            val dp = resources.displayMetrics.density
            val selectedIds = mutableSetOf<String>()
            val listLayout = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((20 * dp).toInt(), (10 * dp).toInt(), (20 * dp).toInt(), (10 * dp).toInt())
            }
            connections.forEach { conn ->
                val alreadyIn = conn.user.id in existingIds
                val cb = CheckBox(ctx).apply {
                    text = conn.user.name + if (alreadyIn) "  [Đã trong nhóm]" else ""
                    isChecked = alreadyIn
                    isEnabled = !alreadyIn
                    if (!alreadyIn) {
                        setOnCheckedChangeListener { _, checked ->
                            if (checked) selectedIds.add(conn.user.id) else selectedIds.remove(conn.user.id)
                        }
                    }
                }
                listLayout.addView(cb)
            }

            MaterialAlertDialogBuilder(ctx)
                .setTitle("Mời thêm vào ${room.title}")
                .setView(ScrollView(ctx).apply { addView(listLayout) })
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Mời") { _, _ ->
                    if (selectedIds.isEmpty()) return@setPositiveButton
                    viewLifecycleOwner.lifecycleScope.launch {
                        val res = ApiClient.apiService.inviteGroupMembers(
                            roomId,
                            InviteGroupMembersRequestDto(selectedIds.toList())
                        )
                        if (isAdded && res.isSuccessful) {
                            Toast.makeText(requireContext(), "Đã thêm thành viên vào nhóm!", Toast.LENGTH_SHORT).show()
                            loadRoomDetail()
                            loadMessages(scrollToBottom = true)
                        }
                    }
                }
                .show()
        }
    }

    private fun confirmLeaveGroup(room: ChatRoomSummaryDto) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Rời khỏi nhóm \"${room.title}\"?")
            .setMessage("Bạn sẽ không còn nhận tin nhắn từ nhóm này nữa.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Rời nhóm") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val res = ApiClient.apiService.leaveChatGroup(roomId)
                    if (isAdded && res.isSuccessful) {
                        Toast.makeText(requireContext(), "Bạn đã rời khỏi nhóm.", Toast.LENGTH_SHORT).show()
                        findNavController().navigateUp()
                    }
                }
            }
            .show()
    }

    private fun toggleBlockUser(targetUserId: String, currentlyBlocked: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val res = if (currentlyBlocked) {
                ApiClient.apiService.unblockChatUser(targetUserId)
            } else {
                ApiClient.apiService.blockChatUser(targetUserId)
            }
            if (isAdded && res.isSuccessful) {
                Toast.makeText(
                    requireContext(),
                    if (currentlyBlocked) "Đã bỏ chặn người dùng." else "Đã chặn người dùng này.",
                    Toast.LENGTH_SHORT
                ).show()
                loadRoomDetail()
            }
        }
    }

    // ==================== MESSAGE ACTIONS: QUICK REACT, 8 REACTIONS, REPLY, FORWARD, COPY, PIN, RECALL ====================

    private fun showMessageActionSheet(msg: DirectChatMessageDto) {
        if (msg.messageType == "SYSTEM" || msg.isRecalled || msg.isExpired || msg.deliveryStatus == "SENDING") return

        val quickEmoji = ChatThemePrefs.getQuickReaction(requireContext())
        val actions = mutableListOf(
            "$quickEmoji Thả nhanh ($quickEmoji)",
            "✨ Chọn 1 trong 8 cảm xúc (👍 ❤️ 😂 😮 😭 😡 🎉 🔥)",
            "↩ Trả lời tin nhắn (Reply)",
            "↪ Chuyển tiếp (Forward)",
            "📋 Sao chép nội dung (Copy)",
            if (msg.isPinned) "📌 Bỏ ghim tin nhắn" else "📌 Ghim lên đầu phòng"
        )
        if (msg.isMine) {
            actions.add("🗑 Thu hồi tin nhắn")
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Tương tác tin nhắn")
            .setItems(actions.toTypedArray()) { _, which ->
                when (which) {
                    0 -> sendReaction(msg.id, quickEmoji)
                    1 -> show8ReactionsDialog(msg)
                    2 -> {
                        replyTarget = msg
                        binding.layoutReplyPreview.visibility = View.VISIBLE
                        binding.tvReplyPreview.text = "Đang trả lời ${msg.senderName}: ${msg.content.take(50)}"
                        binding.etMessageInput.requestFocus()
                    }
                    3 -> showForwardDialog(msg)
                    4 -> {
                        val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("EventHubMessage", msg.content))
                        Toast.makeText(requireContext(), "Đã sao chép tin nhắn!", Toast.LENGTH_SHORT).show()
                    }
                    5 -> {
                        viewLifecycleOwner.lifecycleScope.launch {
                            val res = ApiClient.apiService.togglePinChatMessage(msg.id)
                            if (isAdded && res.isSuccessful) {
                                loadRoomDetail()
                                loadMessages(scrollToBottom = false)
                            }
                        }
                    }
                    6 -> {
                        viewLifecycleOwner.lifecycleScope.launch {
                            val res = ApiClient.apiService.recallChatMessage(msg.id)
                            if (isAdded && res.isSuccessful) {
                                Toast.makeText(requireContext(), "Đã thu hồi tin nhắn", Toast.LENGTH_SHORT).show()
                                loadRoomDetail()
                                loadMessages(scrollToBottom = false)
                            }
                        }
                    }
                }
            }
            .show()
    }

    private fun show8ReactionsDialog(msg: DirectChatMessageDto) {
        val labels = reactionEmojis.map { "$it  (Nhấn chọn — tự lưu làm cảm xúc nhanh)" }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Chọn 8 cảm xúc đa sắc")
            .setItems(labels) { _, idx ->
                val emoji = reactionEmojis[idx]
                ChatThemePrefs.setQuickReaction(requireContext(), emoji)
                sendReaction(msg.id, emoji)
            }
            .show()
    }

    private fun sendReaction(messageId: String, emoji: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val res = ApiClient.apiService.reactChatMessage(messageId, ReactMessageRequestDto(emoji))
            if (isAdded && res.isSuccessful) {
                loadMessages(scrollToBottom = false)
            }
        }
    }

    private fun showForwardDialog(msg: DirectChatMessageDto) {
        viewLifecycleOwner.lifecycleScope.launch {
            val rooms = runCatching { ApiClient.apiService.getChatRooms().body().orEmpty() }.getOrDefault(emptyList())
            if (!isAdded || _binding == null) return@launch
            if (rooms.isEmpty()) return@launch
            val names = rooms.map {
                val badge = if (it.roomType == "GROUP") "[Nhóm] " else ""
                "$badge${it.title}"
            }.toTypedArray()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chuyển tiếp tin nhắn tới...")
                .setItems(names) { _, idx ->
                    val target = rooms[idx]
                    viewLifecycleOwner.lifecycleScope.launch {
                        val res = ApiClient.apiService.forwardChatMessage(msg.id, ForwardMessageRequestDto(target.id))
                        if (isAdded && res.isSuccessful) {
                            Toast.makeText(requireContext(), "Đã chuyển tiếp tới ${target.title}!", Toast.LENGTH_SHORT).show()
                            if (target.id == roomId) loadMessages(scrollToBottom = true)
                        }
                    }
                }
                .show()
        }
    }

    // ==================== CONTACT CARD SHARE, MEDIA VIEWER, VIDEO PLAYER, VOICE PLAYER ====================

    private fun showShareContactCardDialog() {
        viewLifecycleOwner.lifecycleScope.launch {
            val connections = runCatching {
                ApiClient.apiService.getAcceptedConnections().body().orEmpty()
            }.getOrDefault(emptyList())
            if (!isAdded || _binding == null) return@launch
            if (connections.isEmpty()) {
                Toast.makeText(requireContext(), "Danh bạ kết nối của bạn đang trống.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val names = connections.map { "${it.user.name} (${it.user.email ?: it.user.title})" }.toTypedArray()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chia sẻ danh thiếp bạn bè")
                .setItems(names) { _, idx ->
                    val picked = connections[idx].user
                    sendMessagePayload(
                        SendDirectChatMessageRequestDto(
                            messageType = "CONTACT_CARD",
                            content = "[Danh thiếp] ${picked.name}",
                            sharedUserId = picked.id,
                            replyToMessageId = replyTarget?.id,
                            ttlSeconds = selectedTtlSeconds
                        )
                    )
                }
                .show()
        }
    }

    private fun handleContactCardTap(contact: SharedContactDto) {
        if (contact.userId == SessionManager.currentUserId.value) return
        val items = arrayOf("💬 Mở nhắn tin 1-1", "🤝 Gửi lời mời kết nối nhanh")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("${contact.fullName}\n${contact.email}")
            .setItems(items) { _, which ->
                viewLifecycleOwner.lifecycleScope.launch {
                    if (which == 0) {
                        val res = ApiClient.apiService.openDirectChat(OpenDirectChatRequestDto(contact.userId))
                        if (isAdded && res.isSuccessful && res.body() != null) {
                            val r = res.body()!!
                            findNavController().navigate(
                                R.id.chatRoomFragment,
                                bundleOf("roomId" to r.id, "roomTitle" to r.title, "roomType" to "DIRECT")
                            )
                        } else if (isAdded) {
                            Toast.makeText(requireContext(), "Cần kết nối trước khi nhắn tin.", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        val res = ApiClient.apiService.sendInvitation(SendConnectionInvitationRequestDto(null, contact.userId))
                        if (isAdded) {
                            Toast.makeText(
                                requireContext(),
                                if (res.isSuccessful) "Đã gửi lời mời kết nối tới ${contact.fullName}!" else ApiClient.extractErrorMessage(res, "Đã kết nối hoặc đã gửi lời mời."),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
            .show()
    }

    private fun showImageViewerDialog(msg: DirectChatMessageDto) {
        val resolved = EventVisualHelper.resolveMediaUrl(msg.mediaUrl) ?: return
        val iv = ImageView(requireContext()).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            load(resolved) { crossfade(true) }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(msg.fileName ?: "Xem hình ảnh")
            .setView(iv)
            .setNeutralButton("Tải về máy") { _, _ -> downloadMediaToDevice(msg) }
            .setPositiveButton("Đóng", null)
            .show()
    }

    private fun showVideoPlayerDialog(msg: DirectChatMessageDto) {
        val resolved = EventVisualHelper.resolveMediaUrl(msg.mediaUrl) ?: return
        val ctx = requireContext()
        val videoView = VideoView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (260 * resources.displayMetrics.density).toInt()
            )
            setVideoURI(Uri.parse(resolved))
            val mc = MediaController(ctx)
            mc.setAnchorView(this)
            setMediaController(mc)
            setOnPreparedListener { it.start() }
            setOnErrorListener { _, _, _ ->
                Toast.makeText(ctx, "Không phát trực tiếp được định dạng video này, hãy bấm Tải về máy.", Toast.LENGTH_SHORT).show()
                true
            }
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle(msg.fileName ?: "Phát Video")
            .setView(videoView)
            .setNeutralButton("Tải về máy") { _, _ -> downloadMediaToDevice(msg) }
            .setPositiveButton("Đóng") { _, _ -> runCatching { videoView.stopPlayback() } }
            .setOnDismissListener { runCatching { videoView.stopPlayback() } }
            .show()
    }

    private fun togglePlayVoice(msg: DirectChatMessageDto) {
        val resolved = EventVisualHelper.resolveMediaUrl(msg.mediaUrl) ?: return
        if (playingMessageId == msg.id) {
            stopVoicePlayback()
            return
        }
        stopVoicePlayback()
        playingMessageId = msg.id
        messageAdapter.notifyDataSetChanged()
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(resolved)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { stopVoicePlayback() }
                setOnErrorListener { _, _, _ ->
                    stopVoicePlayback()
                    Toast.makeText(requireContext(), "Không thể phát tin nhắn thoại.", Toast.LENGTH_SHORT).show()
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            stopVoicePlayback()
        }
    }

    private fun stopVoicePlayback() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        playingMessageId = null
        if (_binding != null) messageAdapter.notifyDataSetChanged()
    }

    private fun downloadMediaToDevice(msg: DirectChatMessageDto) {
        val resolved = EventVisualHelper.resolveMediaUrl(msg.mediaUrl) ?: return
        val fileName = msg.fileName?.takeIf { it.isNotBlank() } ?: "eventhub_${System.currentTimeMillis()}"
        try {
            val dm = requireContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(resolved))
                .setTitle(fileName)
                .setDescription("Đang tải từ Smart Event Hub Chat")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            dm.enqueue(req)
            Toast.makeText(requireContext(), "Đang tải \"$fileName\" vào thư mục Downloads!", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(requireContext(), "Không thể khởi chạy trình tải xuống.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun uploadAndSendAttachment(uri: Uri, fallbackName: String, fallbackMime: String) {
        Toast.makeText(requireContext(), "Đang tải tệp đính kèm lên máy chủ...", Toast.LENGTH_SHORT).show()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val resolver = requireContext().contentResolver
                val mime = resolver.getType(uri) ?: fallbackMime
                var fileName = fallbackName
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) fileName = c.getString(idx) ?: fileName
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val part = MultipartBody.Part.createFormData("file", fileName, bytes.toRequestBody(mime.toMediaTypeOrNull()))
                val uploadRes = ApiClient.apiService.uploadChatMedia(part)
                if (!isAdded || _binding == null) return@launch
                if (uploadRes.isSuccessful && uploadRes.body() != null) {
                    val uploaded = uploadRes.body()!!
                    sendMessagePayload(
                        SendDirectChatMessageRequestDto(
                            messageType = uploaded.messageType,
                            content = when (uploaded.messageType) {
                                "IMAGE" -> "[Hình ảnh]"
                                "VIDEO" -> "[Video] ${uploaded.fileName}"
                                else -> uploaded.fileName
                            },
                            mediaUrl = uploaded.url,
                            fileName = uploaded.fileName,
                            fileSizeBytes = uploaded.fileSizeBytes,
                            fileSha256 = uploaded.sha256,
                            replyToMessageId = replyTarget?.id,
                            ttlSeconds = selectedTtlSeconds
                        )
                    )
                } else {
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(uploadRes, "Tải tệp thất bại."),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            } catch (ex: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi tải tệp: ${ex.localizedMessage}", Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun sendMessagePayload(request: SendDirectChatMessageRequestDto) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.apiService.sendChatMessage(roomId, request)
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful) {
                    replyTarget = null
                    binding.layoutReplyPreview.visibility = View.GONE
                    loadMessages(scrollToBottom = true)
                } else {
                    loadMessages(scrollToBottom = false)
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(res, "Không thể gửi tin nhắn."),
                        Snackbar.LENGTH_LONG
                    ).show()
                }
            } catch (_: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi kết nối máy chủ — đang giữ tin nhắn để thử lại.", Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadRoomDetail() {
        if (roomId.isBlank()) return
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                val res = ApiClient.apiService.getChatRoomDetail(roomId)
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful && res.body() != null) {
                    val room = res.body()!!
                    currentRoom = room
                    binding.tvChatTitle.text = room.title
                    binding.tvChatSubtitle.text = room.subtitle

                    // Pinned message banner
                    val pinned = room.pinnedMessage
                    if (pinned != null) {
                        binding.layoutPinnedBanner.visibility = View.VISIBLE
                        binding.tvPinnedMessage.text = "📌 Ghim (${pinned.senderName}): ${pinned.content}"
                    } else {
                        binding.layoutPinnedBanner.visibility = View.GONE
                    }

                    // Blocked banner replaces composer (MultiChat USER_BLOCK)
                    if (room.isBlockedByMe) {
                        binding.layoutBlockedBanner.visibility = View.VISIBLE
                        binding.layoutComposerRow.visibility = View.GONE
                    } else {
                        binding.layoutBlockedBanner.visibility = View.GONE
                        binding.layoutComposerRow.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun loadMessages(scrollToBottom: Boolean) {
        if (roomId.isBlank()) return
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                val res = ApiClient.apiService.getChatMessages(roomId, null)
                if (!isAdded || _binding == null) return@launch
                if (res.isSuccessful && res.body() != null) {
                    val msgs = res.body()!!
                    allMessages = msgs
                    val shouldScroll = scrollToBottom || msgs.size > lastRenderedMessageCount
                    lastRenderedMessageCount = msgs.size
                    messageAdapter.submitList(msgs) {
                        if (shouldScroll && msgs.isNotEmpty() && _binding != null && searchQuery.isBlank()) {
                            binding.rvChatMessages.scrollToPosition(msgs.size - 1)
                        }
                    }
                    if (searchQuery.isNotBlank()) {
                        recomputeSearchMatches(jumpToLatest = false)
                    }
                }
            }
        }
    }

    private fun startRealtimeAndCountdownLoops() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    while (isActive) {
                        delay(2500)
                        loadMessages(scrollToBottom = false)
                    }
                }
                // Live 1-second TTL self-destruct countdown ticker
                launch {
                    while (isActive) {
                        delay(1000)
                        val hasActiveTtl = allMessages.any { !it.isRecalled && !it.isExpired && it.expiresAtMillis != null }
                        if (hasActiveTtl && _binding != null) {
                            messageAdapter.notifyDataSetChanged()
                        }
                    }
                }
            }
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
        return String.format(Locale.getDefault(), "%.2f MB", kb / 1024.0)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        recordingTimerJob?.cancel()
        voiceRecorder.cancel()
        stopVoicePlayback()
        _binding = null
    }

    // ==================== ADAPTER ====================

    private class ChatMessageAdapter(
        private val isGroupRoom: () -> Boolean,
        private val accentColorProvider: () -> Int,
        private val highlightQueryProvider: () -> String,
        private val playingMsgIdProvider: () -> String?,
        private val onMessageAction: (DirectChatMessageDto) -> Unit,
        private val onPhotoClick: (DirectChatMessageDto) -> Unit,
        private val onVideoPlay: (DirectChatMessageDto) -> Unit,
        private val onVoicePlay: (DirectChatMessageDto) -> Unit,
        private val onDownloadFile: (DirectChatMessageDto) -> Unit,
        private val onContactAction: (SharedContactDto) -> Unit
    ) : ListAdapter<DirectChatMessageDto, ChatMessageAdapter.MsgViewHolder>(MSG_DIFF) {

        private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MsgViewHolder {
            val binding = ItemChatMessageBubbleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return MsgViewHolder(binding)
        }

        override fun onBindViewHolder(holder: MsgViewHolder, position: Int) {
            holder.bind(getItem(position))
        }

        inner class MsgViewHolder(private val b: ItemChatMessageBubbleBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(msg: DirectChatMessageDto) {
                val ctx = b.root.context
                if (msg.messageType == "SYSTEM") {
                    b.tvSystemMessage.visibility = View.VISIBLE
                    b.tvSystemMessage.text = msg.content
                    b.layoutBubbleAlign.visibility = View.GONE
                    return
                }

                b.tvSystemMessage.visibility = View.GONE
                b.layoutBubbleAlign.visibility = View.VISIBLE
                b.layoutBubbleAlign.gravity = if (msg.isMine) Gravity.END else Gravity.START

                b.tvSenderName.visibility = if (!msg.isMine && isGroupRoom()) View.VISIBLE else View.GONE
                b.tvSenderName.text = msg.senderName

                val accent = accentColorProvider()
                val bubbleBg = if (msg.isMine) accent else ContextCompat.getColor(ctx, R.color.surface)
                val textColor = if (msg.isMine) ContextCompat.getColor(ctx, R.color.white) else ContextCompat.getColor(ctx, R.color.on_surface)
                val metaColor = if (msg.isMine) 0xCCFFFFFF.toInt() else ContextCompat.getColor(ctx, R.color.on_surface_variant)

                b.cardBubble.setCardBackgroundColor(bubbleBg)
                b.tvMessageContent.setTextColor(textColor)
                b.tvMessageMeta.setTextColor(metaColor)

                // Check TTL expiration live on client
                val remainingSec = msg.expiresAtMillis?.let { ((it - System.currentTimeMillis()) / 1000L).toInt() }
                val effectivelyExpired = msg.isExpired || (remainingSec != null && remainingSec <= 0)
                val hidden = msg.isRecalled || effectivelyExpired

                // Forwarded header
                if (!hidden && !msg.forwardedFromName.isNullOrBlank()) {
                    b.tvForwardedLabel.visibility = View.VISIBLE
                    b.tvForwardedLabel.text = "↪ Chuyển tiếp từ ${msg.forwardedFromName}"
                    b.tvForwardedLabel.setTextColor(metaColor)
                } else {
                    b.tvForwardedLabel.visibility = View.GONE
                }

                // Reply quote
                if (!hidden && !msg.replyToPreview.isNullOrBlank()) {
                    b.tvReplyQuote.visibility = View.VISIBLE
                    b.tvReplyQuote.text = "↩ ${msg.replyToPreview}"
                    b.tvReplyQuote.setTextColor(metaColor)
                } else {
                    b.tvReplyQuote.visibility = View.GONE
                }

                // Live TTL countdown chip
                if (!hidden && remainingSec != null && remainingSec > 0) {
                    b.tvTtlChip.visibility = View.VISIBLE
                    b.tvTtlChip.text = "⏱ Tự hủy sau ${remainingSec}s"
                } else {
                    b.tvTtlChip.visibility = View.GONE
                }

                // Reset media views
                b.imgMessagePhoto.visibility = View.GONE
                b.layoutMediaCard.visibility = View.GONE
                b.btnMediaSecondaryAction.visibility = View.GONE

                if (!hidden) {
                    when (msg.messageType) {
                        "IMAGE" -> if (!msg.mediaUrl.isNullOrBlank()) {
                            b.imgMessagePhoto.visibility = View.VISIBLE
                            b.imgMessagePhoto.load(EventVisualHelper.resolveMediaUrl(msg.mediaUrl)) {
                                crossfade(true)
                                placeholder(R.drawable.bg_card_placeholder)
                            }
                            b.imgMessagePhoto.setOnClickListener { onPhotoClick(msg) }
                        }
                        "VIDEO" -> if (!msg.mediaUrl.isNullOrBlank()) {
                            b.layoutMediaCard.visibility = View.VISIBLE
                            b.tvMediaCardTitle.text = "🎬 ${msg.fileName ?: "Video đính kèm"}"
                            b.tvMediaCardTitle.setTextColor(textColor)
                            b.tvMediaCardSubtitle.text = "Video • ${formatFileSize(msg.fileSizeBytes)}"
                            b.tvMediaCardSubtitle.setTextColor(metaColor)
                            b.btnMediaPrimaryAction.text = "▶ Xem Video"
                            b.btnMediaPrimaryAction.setOnClickListener { onVideoPlay(msg) }
                            b.btnMediaSecondaryAction.visibility = View.VISIBLE
                            b.btnMediaSecondaryAction.text = "Tải về"
                            b.btnMediaSecondaryAction.setOnClickListener { onDownloadFile(msg) }
                        }
                        "VOICE" -> if (!msg.mediaUrl.isNullOrBlank()) {
                            val isPlaying = playingMsgIdProvider() == msg.id
                            b.layoutMediaCard.visibility = View.VISIBLE
                            b.tvMediaCardTitle.text = if (isPlaying) "🔊 ▁▃▅▇▅▃▂▅ Đang phát..." else "🎤 ▁▂▄▆▄▂▁▃ Tin nhắn thoại"
                            b.tvMediaCardTitle.setTextColor(textColor)
                            b.tvMediaCardSubtitle.text = "Thời lượng: 0:${String.format(Locale.getDefault(), "%02d", msg.durationSeconds ?: 1)}"
                            b.tvMediaCardSubtitle.setTextColor(metaColor)
                            b.btnMediaPrimaryAction.text = if (isPlaying) "⏸ Dừng" else "▶ Nghe lại"
                            b.btnMediaPrimaryAction.setOnClickListener { onVoicePlay(msg) }
                        }
                        "FILE" -> if (!msg.mediaUrl.isNullOrBlank()) {
                            b.layoutMediaCard.visibility = View.VISIBLE
                            b.tvMediaCardTitle.text = "📎 ${msg.fileName ?: "Tập tin"}"
                            b.tvMediaCardTitle.setTextColor(textColor)
                            val shaShort = msg.fileSha256?.take(10)?.let { " • SHA256:$it…" }.orEmpty()
                            b.tvMediaCardSubtitle.text = "${formatFileSize(msg.fileSizeBytes)}$shaShort"
                            b.tvMediaCardSubtitle.setTextColor(metaColor)
                            b.btnMediaPrimaryAction.text = "⬇ Tải về máy"
                            b.btnMediaPrimaryAction.setOnClickListener { onDownloadFile(msg) }
                        }
                        "CONTACT_CARD" -> msg.sharedContact?.let { contact ->
                            b.layoutMediaCard.visibility = View.VISIBLE
                            b.tvMediaCardTitle.text = "👤 ${contact.fullName}"
                            b.tvMediaCardTitle.setTextColor(textColor)
                            b.tvMediaCardSubtitle.text = "${contact.jobTitle}\n${contact.email}"
                            b.tvMediaCardSubtitle.setTextColor(metaColor)
                            b.btnMediaPrimaryAction.text = "Kết nối / Nhắn tin"
                            b.btnMediaPrimaryAction.setOnClickListener { onContactAction(contact) }
                        }
                    }
                }

                // Content / Sticker / Recalled / Expired + Search Highlight
                if (msg.isRecalled) {
                    b.tvMessageContent.visibility = View.VISIBLE
                    b.tvMessageContent.textSize = 13f
                    b.tvMessageContent.setTypeface(null, Typeface.ITALIC)
                    b.tvMessageContent.text = "Tin nhắn đã được thu hồi"
                } else if (effectivelyExpired) {
                    b.tvMessageContent.visibility = View.VISIBLE
                    b.tvMessageContent.textSize = 13f
                    b.tvMessageContent.setTypeface(null, Typeface.ITALIC)
                    b.tvMessageContent.text = "⏱ Tin nhắn tự hủy đã hết hạn"
                } else if (msg.messageType == "STICKER") {
                    b.tvMessageContent.visibility = View.VISIBLE
                    b.tvMessageContent.textSize = 42f
                    b.tvMessageContent.setTypeface(null, Typeface.NORMAL)
                    b.tvMessageContent.text = msg.content
                } else {
                    val hideBody = msg.messageType in setOf("IMAGE", "VIDEO", "VOICE", "FILE", "CONTACT_CARD")
                    b.tvMessageContent.visibility = if (hideBody) View.GONE else View.VISIBLE
                    b.tvMessageContent.textSize = 14f
                    b.tvMessageContent.setTypeface(null, Typeface.NORMAL)
                    val rawText = (if (msg.isPinned) "📌 " else "") + msg.content
                    b.tvMessageContent.text = applySearchHighlight(rawText, highlightQueryProvider())
                }

                // 4-Step Delivery Ticks (SENDING 🕒 | SENT ✓ | DELIVERED ✓✓ | SEEN ✓✓ xanh)
                val timeStr = if (msg.createdAtMillis > 0L) timeFmt.format(Date(msg.createdAtMillis)) else ""
                val tick = if (msg.isMine) {
                    when (msg.deliveryStatus.uppercase()) {
                        "SENDING" -> " • 🕒 Đang gửi"
                        "SEEN" -> " • ✓✓ Đã xem"
                        "DELIVERED" -> " • ✓✓ Đã nhận"
                        else -> " • ✓ Đã gửi"
                    }
                } else ""
                b.tvMessageMeta.text = "$timeStr$tick"

                if (msg.reactions.isNotEmpty() && !hidden) {
                    b.tvReactions.visibility = View.VISIBLE
                    b.tvReactions.text = msg.reactions.joinToString("  ") {
                        if (it.count > 1) "${it.emoji} ${it.count}" else it.emoji
                    }
                } else {
                    b.tvReactions.visibility = View.GONE
                }

                b.cardBubble.setOnClickListener { onMessageAction(msg) }
                b.cardBubble.setOnLongClickListener {
                    onMessageAction(msg)
                    true
                }
            }

            private fun applySearchHighlight(text: String, query: String): CharSequence {
                if (query.isBlank()) return text
                val normText = ChatThemePrefs.stripAccents(text)
                val normQ = ChatThemePrefs.stripAccents(query)
                if (normQ.isBlank() || !normText.contains(normQ)) return text
                val span = SpannableString(text)
                val idx = normText.indexOf(normQ)
                if (idx >= 0 && idx + normQ.length <= text.length) {
                    span.setSpan(BackgroundColorSpan(Color.parseColor("#88FACC15")), idx, idx + normQ.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                return span
            }

            private fun formatFileSize(bytes: Long?): String {
                val v = bytes ?: 0L
                if (v < 1024L) return "$v B"
                val kb = v / 1024.0
                if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
                return String.format(Locale.getDefault(), "%.2f MB", kb / 1024.0)
            }
        }

        companion object {
            val MSG_DIFF = object : DiffUtil.ItemCallback<DirectChatMessageDto>() {
                override fun areItemsTheSame(oldItem: DirectChatMessageDto, newItem: DirectChatMessageDto): Boolean =
                    oldItem.id == newItem.id

                override fun areContentsTheSame(oldItem: DirectChatMessageDto, newItem: DirectChatMessageDto): Boolean =
                    oldItem == newItem
            }
        }
    }
}
