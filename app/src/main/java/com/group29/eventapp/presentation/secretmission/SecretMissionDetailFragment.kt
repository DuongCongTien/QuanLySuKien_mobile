package com.group29.eventapp.presentation.secretmission

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.group29.eventapp.R
import com.group29.eventapp.common.ButtonLoadingHelper
import com.group29.eventapp.common.DateTimeUtils
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.MissionAssignmentStatus
import com.group29.eventapp.data.model.SecretMissionModel
import com.group29.eventapp.databinding.FragmentSecretMissionDetailBinding
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class SecretMissionDetailFragment : Fragment() {

    private var _binding: FragmentSecretMissionDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SecretMissionDetailViewModel by viewModels()
    private var countDownTimer: CountDownTimer? = null
    private var uploadedFileUrl: String? = null

    private val pickEvidenceImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                uploadSelectedImage(uri)
            }
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSecretMissionDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val missionId = arguments?.getString("missionId") ?: "sm_1"
        val eventId = arguments?.getString("eventId") ?: "event_2"

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigateUp()
            }
        }

        setupActions()
        observeViewModel()

        viewModel.loadMission(missionId, eventId)
    }

    private fun setupActions() {
        MotionHelper.applyPressFeedback(binding.btnUnlockHint)
        MotionHelper.applyPressFeedback(binding.btnSubmitEvidence)
        MotionHelper.applyPressFeedback(binding.btnClaimReward)

        binding.btnUnlockHint.setOnClickListener {
            ButtonLoadingHelper.showLoading(binding.btnUnlockHint, "Đang mở gợi ý...")
            viewModel.unlockHint { success, msg ->
                ButtonLoadingHelper.hideLoading(binding.btnUnlockHint)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnMockScanQr.setOnClickListener {
            scanMissionQrCode()
        }

        binding.btnMockUploadPhoto.setOnClickListener {
            pickEvidenceImageLauncher.launch("image/*")
        }

        binding.btnSubmitEvidence.setOnClickListener {
            val text = binding.etEvidence.text.toString().trim()
            if (text.isEmpty() && uploadedFileUrl.isNullOrBlank()) {
                binding.tilEvidence.error = getString(R.string.val_field_required)
                return@setOnClickListener
            }
            val finalEvidenceText = text.ifBlank { "Đã đính kèm ảnh minh chứng: ${uploadedFileUrl.orEmpty()}" }
            binding.tilEvidence.error = null
            ButtonLoadingHelper.showLoading(binding.btnSubmitEvidence, "Đang gửi minh chứng...")
            viewModel.submitEvidence(finalEvidenceText, uploadedFileUrl) { _, msg ->
                ButtonLoadingHelper.hideLoading(binding.btnSubmitEvidence)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnClaimReward.setOnClickListener {
            ButtonLoadingHelper.showLoading(binding.btnClaimReward, "Đang nhận thưởng...")
            viewModel.claimReward { success, msg ->
                ButtonLoadingHelper.hideLoading(binding.btnClaimReward)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                if (success) {
                    MotionHelper.popCelebration(binding.chipReward)
                    MotionHelper.triggerCelebration(binding.root)
                }
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.missionState.collect { state ->
                    if (state is UiState.Success) {
                        bindMission(state.data)
                    }
                }
            }
        }
    }

    private fun bindMission(mission: SecretMissionModel) {
        binding.tvMissionTitle.text = mission.title
        binding.chipReward.text = "+${mission.rewardPoints} EXP"
        MotionHelper.startSoftGlowPulse(binding.chipReward)
        binding.tvMissionDesc.text = mission.description
        binding.tvBadgeReward.text = "Phần thưởng huy hiệu: ${mission.badgeName}"

        // Countdown timer
        startCountdown(mission.expiresAt)

        // Progressive Hints
        val hints = mission.hints
        val unlockedCount = mission.unlockedHintsCount

        binding.tvHintLevel1.text = if (unlockedCount >= 1 && hints.isNotEmpty()) {
            "Gợi ý 1: ${hints[0]}"
        } else {
            "Gợi ý 1: [Bị khóa - Bấm Mở gợi ý để xem]"
        }

        binding.tvHintLevel2.text = if (unlockedCount >= 2 && hints.size >= 2) {
            "Gợi ý 2: ${hints[1]}"
        } else {
            "Gợi ý 2: [Bị khóa - Cần mở gợi ý 1 trước]"
        }

        binding.tvHintLevel3.text = if (unlockedCount >= 3 && hints.size >= 3) {
            "Gợi ý 3 (Chính xác): ${hints[2]}"
        } else {
            "Gợi ý 3 (Vị trí chính xác): [Bị khóa]"
        }

        binding.btnUnlockHint.isEnabled = unlockedCount < 3 && mission.assignmentStatus != MissionAssignmentStatus.Completed

        // Evidence submission state
        if (mission.assignmentStatus == MissionAssignmentStatus.PendingVerification) {
            binding.btnSubmitEvidence.isEnabled = false
            binding.btnSubmitEvidence.text = "Đang chờ Ban tổ chức duyệt"
            binding.etEvidence.setText(mission.evidenceSubmitted)
            binding.etEvidence.isEnabled = false
        } else if (mission.assignmentStatus == MissionAssignmentStatus.Completed) {
            binding.btnSubmitEvidence.isEnabled = false
            binding.btnSubmitEvidence.text = "Đã duyệt thành công"
            binding.etEvidence.setText(mission.evidenceSubmitted)
            binding.etEvidence.isEnabled = false
        } else {
            binding.btnSubmitEvidence.isEnabled = true
            binding.btnSubmitEvidence.text = getString(R.string.btn_submit_evidence)
            binding.etEvidence.isEnabled = true
        }

        // Single-claim reward lock
        if (mission.isClaimed) {
            binding.btnClaimReward.isEnabled = false
            binding.btnClaimReward.text = "Đã nhận thưởng (Đã khóa)"
            binding.tvClaimStatus.text = "Bạn đã nhận phần thưởng cho nhiệm vụ này rồi."
        } else if (mission.assignmentStatus == MissionAssignmentStatus.Completed) {
            binding.btnClaimReward.isEnabled = true
            binding.btnClaimReward.text = getString(R.string.btn_claim_reward)
            binding.tvClaimStatus.text = "Nhiệm vụ đã được duyệt! Bấm Nhận thưởng ngay."
        } else {
            binding.btnClaimReward.isEnabled = false
            binding.btnClaimReward.text = "Chưa thể nhận thưởng"
            binding.tvClaimStatus.text = "Cần hoàn thành và được Ban tổ chức phê duyệt bằng chứng trước khi nhận thưởng."
        }
    }

    private fun startCountdown(expiresAt: Long) {
        countDownTimer?.cancel()
        val remaining = expiresAt - System.currentTimeMillis()
        if (remaining <= 0) {
            binding.tvCountdown.text = "Thời gian: Đã hết hạn!"
            return
        }

        countDownTimer = object : CountDownTimer(remaining, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                binding.tvCountdown.text = "Thời gian còn lại: ${DateTimeUtils.formatCountdown(millisUntilFinished)}"
            }
            override fun onFinish() {
                binding.tvCountdown.text = "Thời gian: Đã hết hạn!"
            }
        }.start()
    }

    private fun scanMissionQrCode() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        runCatching {
            GmsBarcodeScanning.getClient(requireContext(), options)
                .startScan()
                .addOnSuccessListener { barcode ->
                    val raw = barcode.rawValue?.trim().orEmpty()
                    if (raw.isNotEmpty()) {
                        binding.etEvidence.setText(raw)
                        Toast.makeText(requireContext(), "Đã quét mã QR vào minh chứng.", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener {
                    showManualQrFallbackDialog()
                }
        }.onFailure {
            showManualQrFallbackDialog()
        }
    }

    private fun showManualQrFallbackDialog() {
        val input = EditText(requireContext()).apply {
            hint = "Nhập mã QR tại điểm nhiệm vụ"
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Nhập mã QR nhiệm vụ")
            .setView(input)
            .setPositiveButton("Xác nhận") { _, _ ->
                val value = input.text?.toString()?.trim().orEmpty()
                if (value.isNotEmpty()) {
                    binding.etEvidence.setText(value)
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun uploadSelectedImage(uri: Uri) {
        val resolver = requireContext().contentResolver
        val mimeType = resolver.getType(uri) ?: "image/jpeg"
        val fileName = resolveFileName(uri)
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || bytes.isEmpty()) {
            Toast.makeText(requireContext(), "Không thể đọc tệp ảnh đã chọn.", Toast.LENGTH_SHORT).show()
            return
        }
        val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", fileName, body)

        ButtonLoadingHelper.showLoading(binding.btnMockUploadPhoto, "Đang tải ảnh...")
        viewModel.uploadEvidencePhoto(part) { success, fileUrl, msg ->
            ButtonLoadingHelper.hideLoading(binding.btnMockUploadPhoto)
            if (success && !fileUrl.isNullOrBlank()) {
                uploadedFileUrl = fileUrl
                binding.btnMockUploadPhoto.text = "Đã tải: $fileName"
                if (binding.etEvidence.text.isNullOrBlank()) {
                    binding.etEvidence.setText("Ảnh minh chứng: $fileName")
                }
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun resolveFileName(uri: Uri): String {
        requireContext().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return "evidence_${System.currentTimeMillis()}.jpg"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countDownTimer?.cancel()
        _binding = null
    }
}
