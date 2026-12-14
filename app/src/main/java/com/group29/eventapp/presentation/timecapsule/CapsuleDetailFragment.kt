package com.group29.eventapp.presentation.timecapsule

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.group29.eventapp.R
import com.group29.eventapp.common.DateTimeUtils
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.CapsuleAttachmentModel
import com.group29.eventapp.data.model.TimeCapsuleModel
import com.group29.eventapp.data.model.TimeCapsuleStatus
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.databinding.FragmentCapsuleDetailBinding
import kotlinx.coroutines.launch

class CapsuleDetailFragment : Fragment() {

    private var _binding: FragmentCapsuleDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CapsuleDetailViewModel by viewModels()
    private var countDownTimer: CountDownTimer? = null
    private var currentPrimaryAttachment: CapsuleAttachmentModel? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCapsuleDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val capsuleId = arguments?.getString("capsuleId") ?: "tc_1"

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigateUp()
            }
        }

        setupActions()
        observeViewModel()

        viewModel.loadCapsule(capsuleId)
    }

    private fun setupActions() {
        MotionHelper.applyPressFeedback(binding.btnTryOpenNow)
        MotionHelper.applyPressFeedback(binding.btnReply)
        MotionHelper.applyPressFeedback(binding.btnShare)

        binding.btnTryOpenNow.setOnClickListener {
            viewModel.openCapsule { success, msg ->
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                if (success && _binding != null) {
                    MotionHelper.triggerCelebration(binding.root)
                } else if (!success && _binding != null) {
                    MotionHelper.shakeError(binding.ivLockedIcon)
                }
            }
        }

        binding.btnRetryFile.setOnClickListener {
            binding.cardFileError.visibility = View.GONE
            currentPrimaryAttachment?.let { loadAttachmentPreview(it) }
        }

        binding.btnReply.setOnClickListener {
            openRepliesDialog()
        }

        binding.btnShare.setOnClickListener {
            binding.btnShare.isEnabled = false
            viewModel.createShareLink { success, shareUrl, msg ->
                binding.btnShare.isEnabled = true
                if (success && !shareUrl.isNullOrBlank()) {
                    val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Time Capsule Share Link", shareUrl))
                    Toast.makeText(requireContext(), "Đã sao chép liên kết chia sẻ!", Toast.LENGTH_SHORT).show()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Mở Hộp thời gian Smart Event Hub")
                        putExtra(Intent.EXTRA_TEXT, shareUrl)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Chia sẻ Hộp thời gian"))
                } else {
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.capsuleState.collect { state ->
                    if (state is UiState.Success) {
                        bindCapsule(state.data)
                    }
                }
            }
        }
    }

    private fun bindCapsule(capsule: TimeCapsuleModel) {
        val isLocked = (capsule.status == TimeCapsuleStatus.Locked || capsule.status == TimeCapsuleStatus.Sealed) &&
                System.currentTimeMillis() < capsule.unlockAt

        if (isLocked) {
            binding.layoutLockedView.visibility = View.VISIBLE
            binding.layoutUnlockedView.visibility = View.GONE

            binding.tvLockedTitle.text = capsule.title
            MotionHelper.startSoftGlowPulse(binding.ivLockedIcon)
            MotionHelper.startGentleFloat(binding.ivLockedIcon, amplitudeDp = 5f, durationMs = 2200L)
            startCountdown(capsule.unlockAt)
        } else {
            binding.layoutLockedView.visibility = View.GONE
            binding.layoutUnlockedView.visibility = View.VISIBLE
            MotionHelper.fadeInStaggered(listOf(binding.layoutUnlockedView))

            binding.tvUnlockedTitle.text = capsule.title
            binding.tvSenderRecipient.text = "Từ: ${capsule.creatorName} • Gửi tới: ${capsule.recipientName}"

            val createdStr = DateTimeUtils.formatDateTime(capsule.createdAt)
            val openedStr = capsule.openedAt?.let { DateTimeUtils.formatDateTime(it) } ?: "Chưa ghi nhận"
            binding.tvDatesInfo.text = "Niêm phong: $createdStr • Mở khóa: $openedStr"

            binding.tvUnlockedMessage.text = capsule.message
            renderAttachments(capsule)

            // If it's AvailableToOpen (not yet marked Opened in repo), allow open
            if (capsule.status == TimeCapsuleStatus.AvailableToOpen) {
                viewModel.openCapsule { _, _ -> }
            }
        }
    }

    private fun renderAttachments(capsule: TimeCapsuleModel) {
        val attachments = capsule.attachments
        if (attachments.isEmpty()) {
            currentPrimaryAttachment = null
            binding.ivAttachment.visibility = View.GONE
            binding.cardFileError.visibility = View.GONE
            return
        }

        val summaryLines = attachments.joinToString("\n") { att ->
            "• ${att.fileName} (${att.size / 1024} KB)"
        }
        binding.tvUnlockedMessage.text = "${capsule.message}\n\nTệp đính kèm (${attachments.size}):\n$summaryLines"

        val firstImage = attachments.firstOrNull { it.contentType.startsWith("image/", ignoreCase = true) }
        if (firstImage != null) {
            currentPrimaryAttachment = firstImage
            loadAttachmentPreview(firstImage)
        } else {
            currentPrimaryAttachment = null
            binding.ivAttachment.visibility = View.GONE
        }
    }

    private fun loadAttachmentPreview(attachment: CapsuleAttachmentModel) {
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = ApiClient.fetchBinary(attachment.downloadUrl)
            if (_binding == null) return@launch
            if (bytes != null && bytes.isNotEmpty()) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    binding.ivAttachment.visibility = View.VISIBLE
                    binding.ivAttachment.setImageBitmap(bmp)
                    binding.cardFileError.visibility = View.GONE
                    return@launch
                }
            }
            binding.ivAttachment.visibility = View.GONE
            binding.cardFileError.visibility = View.VISIBLE
        }
    }

    private fun openRepliesDialog() {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val tvReplies = TextView(requireContext()).apply {
            text = "Đang tải phản hồi..."
        }
        val inputReply = EditText(requireContext()).apply {
            hint = "Nhập lời phản hồi thông điệp..."
            minLines = 2
        }
        container.addView(tvReplies)
        container.addView(inputReply)

        viewModel.loadReplies { res ->
            res.onSuccess { replies ->
                tvReplies.text = if (replies.isEmpty()) {
                    "Chưa có phản hồi nào."
                } else {
                    replies.joinToString("\n\n") { reply ->
                        "${reply.authorName} (${DateTimeUtils.formatDateTime(reply.createdAt)}):\n${reply.content}"
                    }
                }
            }.onFailure { err ->
                tvReplies.text = err.message ?: "Không tải được phản hồi."
            }
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Phản hồi Hộp thời gian")
            .setView(container)
            .setPositiveButton("Gửi phản hồi") { _, _ ->
                val text = inputReply.text?.toString()?.trim().orEmpty()
                if (text.isEmpty()) {
                    Toast.makeText(requireContext(), "Vui lòng nhập nội dung phản hồi.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.addReply(text) { _, msg ->
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.btn_close, null)
            .show()
    }

    private fun startCountdown(unlockAt: Long) {
        countDownTimer?.cancel()
        val remaining = unlockAt - System.currentTimeMillis()
        if (remaining <= 0) {
            binding.tvLockedCountdown.text = "00:00:00 (Đã tới giờ mở khóa!)"
            return
        }

        countDownTimer = object : CountDownTimer(remaining, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                binding.tvLockedCountdown.text = DateTimeUtils.formatCountdown(millisUntilFinished)
            }
            override fun onFinish() {
                binding.tvLockedCountdown.text = "00:00:00 (Đã tới giờ mở khóa!)"
            }
        }.start()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countDownTimer?.cancel()
        _binding = null
    }
}
