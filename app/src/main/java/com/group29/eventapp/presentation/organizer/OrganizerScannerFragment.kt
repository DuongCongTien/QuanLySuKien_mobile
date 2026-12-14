package com.group29.eventapp.presentation.organizer

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.group29.eventapp.R
import com.group29.eventapp.common.AppError
import com.group29.eventapp.common.DateTimeUtils
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.ManualCheckInRequestDto
import com.group29.eventapp.data.remote.RegistrationDto
import com.group29.eventapp.data.remote.ScanQrRequestDto
import com.group29.eventapp.databinding.DialogScanResultBinding
import com.group29.eventapp.databinding.FragmentOrganizerScannerBinding
import kotlinx.coroutines.launch

class OrganizerScannerFragment : Fragment() {

    private var _binding: FragmentOrganizerScannerBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOrganizerScannerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (!SessionManager.isOrganizer()) {
            showPermissionDenied()
            return
        }

        setupScannerActions()
        MotionHelper.startLaserSweep(binding.viewScannerLaser, binding.ivScannerFrame)
        MotionHelper.applyPressFeedback(binding.btnOpenCameraScan)
        MotionHelper.applyPressFeedback(binding.btnManualTicketInput)
    }

    private fun showPermissionDenied() {
        binding.includePermissionDenied.layoutErrorRoot.visibility = View.VISIBLE
        binding.includePermissionDenied.tvErrorMessage.text = AppError.PERMISSION_DENIED.defaultMessage
        binding.includePermissionDenied.btnRetry.text = "Quay lại"
        binding.includePermissionDenied.btnRetry.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun setupScannerActions() {
        binding.ivScannerFrame.setOnClickListener {
            launchCameraQrScanner()
        }

        binding.btnOpenCameraScan.setOnClickListener {
            launchCameraQrScanner()
        }

        binding.btnManualTicketInput.setOnClickListener {
            showManualTicketInputDialog()
        }

        binding.btnSimulateSuccess.setOnClickListener {
            scanFirstMatchingTicket(eventId = "event_2", wantCheckedIn = false, wantCancelled = false)
        }

        binding.btnSimulateAlreadyChecked.setOnClickListener {
            scanFirstMatchingTicket(eventId = "event_2", wantCheckedIn = true, wantCancelled = false)
        }

        binding.btnSimulateWrongEvent.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val attendees = fetchAttendees("event_2")
                val sampleTicket = attendees.firstOrNull()?.ticketCode ?: "SEH-UNKNOWN"
                executeServerScan(qrOrTicket = sampleTicket, targetEventId = "event_1")
            }
        }

        binding.btnSimulateCancelled.setOnClickListener {
            scanFirstMatchingTicket(eventId = "event_2", wantCheckedIn = false, wantCancelled = true)
        }

        binding.btnSimulateOutOfTime.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val attendees = fetchAttendees("event_5")
                val sampleTicket = attendees.firstOrNull()?.ticketCode ?: "SEH-ENDED-01"
                executeServerScan(qrOrTicket = sampleTicket, targetEventId = "event_5")
            }
        }

        binding.btnSimulateNoPermission.setOnClickListener {
            executeServerScan(qrOrTicket = "INVALID-TICKET-CODE", targetEventId = "event_2")
        }

        binding.btnSimulateNetworkError.setOnClickListener {
            showManualTicketInputDialog()
        }
    }

    private fun showManualTicketInputDialog() {
        val input = EditText(requireContext()).apply {
            hint = "Nhập mã vé hoặc QR Token"
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Soát vé qua Server")
            .setView(input)
            .setPositiveButton("Kiểm tra") { _, _ ->
                val code = input.text?.toString()?.trim().orEmpty()
                if (code.isNotEmpty()) {
                    executeServerScan(qrOrTicket = code, targetEventId = null)
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun scanFirstMatchingTicket(eventId: String, wantCheckedIn: Boolean, wantCancelled: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val attendees = fetchAttendees(eventId)
            val matched = when {
                wantCancelled -> attendees.firstOrNull { it.status == "CANCELLED" }
                wantCheckedIn -> attendees.firstOrNull { it.checkInStatus == "CHECKED_IN" }
                else -> attendees.firstOrNull { it.status == "REGISTERED" && it.checkInStatus == "NOT_CHECKED_IN" }
            }
            if (matched == null) {
                Toast.makeText(requireContext(), "Không có vé phù hợp trạng thái này trong SQL Server.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            executeServerScan(qrOrTicket = matched.qrToken.ifBlank { matched.ticketCode }, targetEventId = eventId)
        }
    }

    private suspend fun fetchAttendees(eventId: String): List<RegistrationDto> {
        return runCatching {
            val res = ApiClient.apiService.getOrganizerEventAttendees(eventId)
            if (res.isSuccessful) res.body().orEmpty() else emptyList()
        }.getOrDefault(emptyList())
    }

    private fun launchCameraQrScanner() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        runCatching {
            GmsBarcodeScanning.getClient(requireContext(), options)
                .startScan()
                .addOnSuccessListener { barcode ->
                    val raw = barcode.rawValue?.trim()
                    if (!raw.isNullOrEmpty()) {
                        executeServerScan(qrOrTicket = raw, targetEventId = null)
                    } else {
                        Toast.makeText(requireContext(), "Không đọc được nội dung mã QR.", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener {
                    showManualTicketInputDialog()
                }
        }.onFailure {
            showManualTicketInputDialog()
        }
    }

    private fun executeServerScan(qrOrTicket: String, targetEventId: String?) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val trimmed = qrOrTicket.trim()
                val isSignedQrToken = trimmed.count { it == '.' } >= 2
                val res = if (isSignedQrToken) {
                    ApiClient.apiService.scanQrTicket(
                        ScanQrRequestDto(qrToken = trimmed, eventId = targetEventId)
                    )
                } else {
                    ApiClient.apiService.manualCheckIn(
                        ManualCheckInRequestDto(ticketCode = trimmed, eventId = targetEventId)
                    )
                }
                val body = res.body()
                if (!res.isSuccessful || body == null) {
                    showScanResult(
                        isSuccess = false,
                        title = "Không thể soát vé",
                        desc = ApiClient.extractErrorMessage(res, "Lỗi xác thực vé từ máy chủ"),
                        attendee = "Không xác định",
                        ticketCode = qrOrTicket,
                        time = DateTimeUtils.formatDateTime(System.currentTimeMillis())
                    )
                    return@launch
                }

                val isSuccess = body.scanResult == "VALID"
                val title = when (body.scanResult) {
                    "VALID" -> "Check-in thành công!"
                    "ALREADY_CHECKED_IN" -> "Vé đã được check-in trước đó!"
                    "EVENT_ENDED" -> "Sự kiện đã kết thúc!"
                    else -> "Vé không hợp lệ!"
                }
                showScanResult(
                    isSuccess = isSuccess,
                    title = title,
                    desc = body.message,
                    attendee = listOfNotNull(body.attendeeName, body.attendeeEmail?.let { "($it)" }).joinToString(" ")
                        .ifBlank { "Không xác định" },
                    ticketCode = body.ticketCode ?: qrOrTicket,
                    time = body.checkedInAtMillis?.let { DateTimeUtils.formatDateTime(it) } ?: "Chưa check-in"
                )
            } catch (e: Exception) {
                showScanResult(
                    isSuccess = false,
                    title = "Lỗi kết nối máy chủ!",
                    desc = e.message ?: AppError.NETWORK_SIMULATED_ERROR.defaultMessage,
                    attendee = "Chưa xác định",
                    ticketCode = qrOrTicket,
                    time = "Không thể đồng bộ dữ liệu"
                )
            }
        }
    }

    private fun showScanResult(
        isSuccess: Boolean,
        title: String,
        desc: String,
        attendee: String,
        ticketCode: String,
        time: String
    ) {
        val bottomSheet = BottomSheetDialog(requireContext())
        val dialogBinding = DialogScanResultBinding.inflate(layoutInflater)
        bottomSheet.setContentView(dialogBinding.root)

        with(dialogBinding) {
            tvScanResultTitle.text = title
            tvScanResultDesc.text = desc
            tvAttendeeName.text = "Người tham dự: $attendee"
            tvTicketCode.text = "Mã vé: $ticketCode"
            tvCheckInTime.text = "Thời gian: $time"

            if (isSuccess) {
                ivScanResultIcon.setImageResource(R.drawable.ic_check)
                ivScanResultIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.status_success))
                tvScanResultTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_success))
                MotionHelper.popCelebration(ivScanResultIcon)
                MotionHelper.triggerCelebration(binding.root)
            } else {
                ivScanResultIcon.setImageResource(R.drawable.ic_error)
                ivScanResultIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.status_error))
                tvScanResultTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_error))
                MotionHelper.shakeError(ivScanResultIcon)
            }

            btnDismissScanResult.setOnClickListener {
                bottomSheet.dismiss()
            }
        }

        bottomSheet.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
