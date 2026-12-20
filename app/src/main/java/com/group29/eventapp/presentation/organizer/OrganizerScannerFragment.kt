package com.group29.eventapp.presentation.organizer

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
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
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class OrganizerScannerFragment : Fragment() {

    private var _binding: FragmentOrganizerScannerBinding? = null
    private val binding get() = _binding!!

    private var targetEventIdArg: String? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null
    private var isTorchEnabled: Boolean = false
    private var cameraExecutor: ExecutorService? = null
    private var barcodeScanner: BarcodeScanner? = null

    @Volatile
    private var isProcessingScan: Boolean = false

    @Volatile
    private var lastScannedRaw: String = ""

    @Volatile
    private var lastScannedAtMillis: Long = 0L

    private val requestCameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (_binding == null || !isAdded) return@registerForActivityResult
            if (granted) {
                startLiveCameraScanner()
            } else {
                binding.tvCameraStatus.text = "Chưa có quyền Camera • Bấm Quét QR Camera để cấp quyền"
                Toast.makeText(
                    requireContext(),
                    "Cần cấp quyền Camera để quét mã QR trực tiếp. Bạn vẫn có thể bấm Nhập mã vé.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetEventIdArg = arguments?.getString("eventId")?.takeIf { it.isNotBlank() }
    }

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

        cameraExecutor = Executors.newSingleThreadExecutor()
        val scannerOptions = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        barcodeScanner = BarcodeScanning.getClient(scannerOptions)

        setupScannerActions()
        MotionHelper.startLaserSweep(binding.viewScannerLaser, binding.ivScannerFrame)
        MotionHelper.applyPressFeedback(binding.btnOpenCameraScan)
        MotionHelper.applyPressFeedback(binding.btnManualTicketInput)

        ensureCameraPermissionAndStart()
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
            ensureCameraPermissionAndStart(resetScanLock = true)
        }

        binding.btnOpenCameraScan.setOnClickListener {
            ensureCameraPermissionAndStart(resetScanLock = true)
        }

        binding.btnToggleFlash.setOnClickListener {
            val cam = activeCamera
            if (cam == null || !cam.cameraInfo.hasFlashUnit()) {
                Toast.makeText(requireContext(), "Thiết bị không hỗ trợ đèn flash.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            isTorchEnabled = !isTorchEnabled
            cam.cameraControl.enableTorch(isTorchEnabled)
            binding.btnToggleFlash.text = if (isTorchEnabled) "Đèn flash: Bật" else "Đèn flash: Tắt"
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

    private fun ensureCameraPermissionAndStart(resetScanLock: Boolean = false) {
        if (resetScanLock) {
            isProcessingScan = false
            lastScannedRaw = ""
        }
        val granted = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            if (activeCamera != null && resetScanLock) {
                binding.tvCameraStatus.text = "Camera sẵn sàng • Đưa mã QR vào giữa khung"
                Toast.makeText(requireContext(), "Đã sẵn sàng quét mã QR tiếp theo", Toast.LENGTH_SHORT).show()
            } else {
                startLiveCameraScanner()
            }
        } else {
            binding.tvCameraStatus.text = "Đang yêu cầu quyền Camera..."
            requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startLiveCameraScanner() {
        val ctx = context ?: return
        binding.tvCameraStatus.text = "Đang khởi động camera..."
        val providerFuture = ProcessCameraProvider.getInstance(ctx)
        providerFuture.addListener({
            if (_binding == null || !isAdded) return@addListener
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = binding.previewViewCamera.surfaceProvider
                }

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                val executor = cameraExecutor ?: Executors.newSingleThreadExecutor().also { cameraExecutor = it }
                analysis.setAnalyzer(executor) { imageProxy ->
                    processCameraFrame(imageProxy)
                }

                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> throw IllegalStateException("Thiết bị không có camera khả dụng.")
                }

                provider.unbindAll()
                val camera = provider.bindToLifecycle(viewLifecycleOwner, selector, preview, analysis)
                activeCamera = camera
                isTorchEnabled = false
                binding.btnToggleFlash.visibility = if (camera.cameraInfo.hasFlashUnit()) View.VISIBLE else View.GONE
                binding.btnToggleFlash.text = "Đèn flash: Tắt"
                binding.tvCameraStatus.text = "Camera đang hoạt động • Đưa mã QR vào khung"
            } catch (ex: Exception) {
                if (_binding != null && isAdded) {
                    binding.tvCameraStatus.text = "Không mở được camera: ${ex.localizedMessage ?: "Lỗi thiết bị"}"
                    Toast.makeText(
                        requireContext(),
                        "Không thể khởi động camera (${ex.localizedMessage ?: "lỗi thiết bị"}). Vui lòng dùng Nhập mã vé.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    @SuppressLint("UnsafeOptInUsageError")
    private fun processCameraFrame(imageProxy: ImageProxy) {
        val scanner = barcodeScanner
        val mediaImage = imageProxy.image
        if (scanner == null || mediaImage == null || isProcessingScan) {
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                if (isProcessingScan) return@addOnSuccessListener
                val raw = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { s -> s.isNotEmpty() } }
                    ?: return@addOnSuccessListener

                val now = System.currentTimeMillis()
                if (raw == lastScannedRaw && (now - lastScannedAtMillis) < 2500L) {
                    return@addOnSuccessListener
                }

                isProcessingScan = true
                lastScannedRaw = raw
                lastScannedAtMillis = now

                activity?.runOnUiThread {
                    if (_binding == null || !isAdded) return@runOnUiThread
                    MotionHelper.performConfirmHaptic(binding.ivScannerFrame)
                    binding.tvCameraStatus.text = "Đã nhận diện mã QR • Đang xác thực..."
                    executeServerScan(qrOrTicket = raw, targetEventId = targetEventIdArg)
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun showManualTicketInputDialog() {
        isProcessingScan = true
        val input = EditText(requireContext()).apply {
            hint = "Nhập mã vé hoặc QR Token"
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Soát vé qua Server")
            .setView(input)
            .setPositiveButton("Kiểm tra") { _, _ ->
                val code = input.text?.toString()?.trim().orEmpty()
                if (code.isNotEmpty()) {
                    executeServerScan(qrOrTicket = code, targetEventId = targetEventIdArg)
                } else {
                    isProcessingScan = false
                }
            }
            .setNegativeButton("Hủy") { _, _ ->
                isProcessingScan = false
            }
            .setOnCancelListener {
                isProcessingScan = false
            }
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
                if (_binding == null || !isAdded) return@launch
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
                if (_binding == null || !isAdded) return@launch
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

        bottomSheet.setOnDismissListener {
            isProcessingScan = false
            if (_binding != null && isAdded && activeCamera != null) {
                binding.tvCameraStatus.text = "Camera đang hoạt động • Đưa mã QR vào khung"
            }
        }

        bottomSheet.show()
    }

    override fun onDestroyView() {
        runCatching { cameraProvider?.unbindAll() }
        activeCamera = null
        cameraProvider = null
        runCatching { barcodeScanner?.close() }
        barcodeScanner = null
        runCatching { cameraExecutor?.shutdown() }
        cameraExecutor = null
        super.onDestroyView()
        _binding = null
    }
}
