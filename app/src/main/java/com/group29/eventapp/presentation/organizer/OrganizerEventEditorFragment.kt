package com.group29.eventapp.presentation.organizer

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.group29.eventapp.R
import com.group29.eventapp.common.ButtonLoadingHelper
import com.group29.eventapp.common.EventVisualHelper
import com.group29.eventapp.common.MotionHelper
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import com.group29.eventapp.data.model.EventStatus
import com.group29.eventapp.data.model.MapMarkerModel
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.CreateEventRequestDto
import com.group29.eventapp.data.remote.CreateFaqInputDto
import com.group29.eventapp.data.remote.CreateMapMarkerInputDto
import com.group29.eventapp.data.remote.CreateSessionInputDto
import com.group29.eventapp.data.remote.CreateSpeakerInputDto
import com.group29.eventapp.data.remote.EventUtilitiesDto
import com.group29.eventapp.databinding.FragmentOrganizerEventEditorBinding
import com.group29.eventapp.presentation.map.VenueFloorPlanView
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class OrganizerEventEditorFragment : Fragment() {

    private var _binding: FragmentOrganizerEventEditorBinding? = null
    private val binding get() = _binding!!

    private var eventId: String? = null
    private var startTimeMillis: Long = defaultStartTime()
    private var endTimeMillis: Long = defaultStartTime() + TimeUnit.HOURS.toMillis(8)

    private val speakers = mutableListOf<CreateSpeakerInputDto>()
    private val sessions = mutableListOf<CreateSessionInputDto>()
    private val mapMarkers = mutableListOf<CreateMapMarkerInputDto>()
    private val faqs = mutableListOf<CreateFaqInputDto>()

    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    private val timeOnlyFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    private val categories = listOf(
        "Công nghệ",
        "Workshop",
        "Khởi nghiệp",
        "Kỹ năng nghề nghiệp",
        "AI & Data",
        "Văn hóa - Nghệ thuật",
        "Giáo dục",
        "Thể thao"
    )

    private val markerTypes = listOf(
        "STAGE" to "Sân khấu chính",
        "ROOM" to "Phòng hội thảo",
        "BOOTH" to "Khu triển lãm / Gian hàng",
        "FOOD" to "Ăn uống & Cà phê",
        "WC" to "Phòng vệ sinh (WC)",
        "SUPPORT" to "Hỗ trợ & Check-in",
        "EXIT" to "Lối thoát hiểm"
    )

    private val presetCovers = mapOf(
        "tech" to "https://images.unsplash.com/photo-1540575467063-178a50c2df87?w=1200&q=80",
        "workshop" to "https://images.unsplash.com/photo-1552664730-d307ca884978?w=1200&q=80",
        "conference" to "https://images.unsplash.com/photo-1505373877841-8d25f7d46678?w=1200&q=80",
        "music" to "https://images.unsplash.com/photo-1492684223066-81342ee5ff30?w=1200&q=80"
    )

    private val pickCoverLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            uploadSelectedCover(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        eventId = arguments?.getString("eventId")?.takeIf { it.isNotBlank() }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOrganizerEventEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigateUp()
            }
        }

        setupCategoryDropdown()
        setupCoverSection()
        setupDateTimePickers()
        setupSpeakersSection()
        setupSessionsSection()
        setupMapSection()
        setupFaqsSection()
        setupActionButtons()

        if (eventId != null) {
            binding.layoutManageStatusActions.visibility = View.VISIBLE
            loadExistingEvent(eventId!!)
        } else {
            binding.toolbar.title = "Tạo sự kiện mới"
            binding.layoutManageStatusActions.visibility = View.GONE
            val defaultCover = presetCovers["tech"]!!
            binding.etCoverUrl.setText(defaultCover)
            renderCoverPreview(defaultCover)
            updateDateTimeButtons()
            renderSpeakersList()
            renderSessionsList()
            renderMapMarkersList()
            renderFaqsList()
        }
    }

    private fun defaultStartTime(): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 2)
        cal.set(Calendar.HOUR_OF_DAY, 8)
        cal.set(Calendar.MINUTE, 30)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun setupCategoryDropdown() {
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, categories)
        binding.etEventCategory.setAdapter(adapter)
    }

    private fun setupCoverSection() {
        binding.btnPickCoverGallery.setOnClickListener {
            pickCoverLauncher.launch("image/*")
        }
        binding.chipCoverTech.setOnClickListener {
            val url = presetCovers["tech"]!!
            binding.etCoverUrl.setText(url)
            renderCoverPreview(url)
        }
        binding.chipCoverWorkshop.setOnClickListener {
            val url = presetCovers["workshop"]!!
            binding.etCoverUrl.setText(url)
            renderCoverPreview(url)
        }
        binding.chipCoverConference.setOnClickListener {
            val url = presetCovers["conference"]!!
            binding.etCoverUrl.setText(url)
            renderCoverPreview(url)
        }
        binding.chipCoverMusic.setOnClickListener {
            val url = presetCovers["music"]!!
            binding.etCoverUrl.setText(url)
            renderCoverPreview(url)
        }

        binding.etCoverUrl.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val url = s?.toString()?.trim().orEmpty()
                if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("/api/v1/media/")) {
                    renderCoverPreview(url)
                }
            }
        })
    }

    private fun uploadSelectedCover(uri: Uri) {
        binding.imgCoverPreview.load(uri) { crossfade(true) }
        binding.btnPickCoverGallery.isEnabled = false
        binding.btnPickCoverGallery.text = "Đang tải ảnh lên máy chủ..."

        lifecycleScope.launch {
            try {
                val resolver = requireContext().contentResolver
                val mimeType = resolver.getType(uri) ?: "image/jpeg"
                var fileName = "event_cover.jpg"
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes == null || bytes.isEmpty()) {
                    throw IllegalStateException("Không đọc được tệp ảnh từ bộ sưu tập.")
                }
                val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
                val part = MultipartBody.Part.createFormData("file", fileName, body)
                val res = ApiClient.apiService.uploadEventCover(part)
                if (!isAdded || _binding == null) return@launch

                if (res.isSuccessful && res.body() != null) {
                    val uploadedUrl = res.body()!!.coverUrl.ifBlank { res.body()!!.url }
                    binding.etCoverUrl.setText(uploadedUrl)
                    renderCoverPreview(uploadedUrl)
                    Toast.makeText(requireContext(), "Đã tải ảnh bìa từ bộ sưu tập thành công!", Toast.LENGTH_SHORT).show()
                } else {
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(res, "Tải ảnh bìa thất bại."),
                        Snackbar.LENGTH_LONG
                    ).show()
                }
            } catch (ex: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi tải ảnh: ${ex.localizedMessage ?: "Thử lại sau"}", Snackbar.LENGTH_LONG).show()
                }
            } finally {
                if (isAdded && _binding != null) {
                    binding.btnPickCoverGallery.isEnabled = true
                    binding.btnPickCoverGallery.text = "Chọn ảnh bìa từ bộ sưu tập thiết bị"
                }
            }
        }
    }

    private fun renderCoverPreview(url: String?) {
        val resolved = EventVisualHelper.resolveMediaUrl(url)
        if (resolved.isNullOrBlank()) {
            binding.imgCoverPreview.setImageResource(R.drawable.bg_cover_tech)
            return
        }
        binding.imgCoverPreview.load(resolved) {
            crossfade(true)
            placeholder(R.drawable.bg_cover_tech)
            error(R.drawable.bg_cover_tech)
        }
    }

    private fun setupDateTimePickers() {
        binding.btnPickStartTime.setOnClickListener {
            pickDateTime(startTimeMillis) { picked ->
                startTimeMillis = picked
                if (endTimeMillis <= startTimeMillis) {
                    endTimeMillis = startTimeMillis + TimeUnit.HOURS.toMillis(4)
                }
                updateDateTimeButtons()
            }
        }

        binding.btnPickEndTime.setOnClickListener {
            pickDateTime(endTimeMillis) { picked ->
                if (picked <= startTimeMillis) {
                    Toast.makeText(
                        requireContext(),
                        "Thời gian kết thúc phải sau thời gian bắt đầu",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    endTimeMillis = picked
                    updateDateTimeButtons()
                }
            }
        }
    }

    private fun pickDateTime(initialMillis: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, month)
                cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                TimePickerDialog(
                    requireContext(),
                    { _, hourOfDay, minute ->
                        cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                        cal.set(Calendar.MINUTE, minute)
                        cal.set(Calendar.SECOND, 0)
                        onPicked(cal.timeInMillis)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun updateDateTimeButtons() {
        binding.btnPickStartTime.text = "Bắt đầu:\n${dateTimeFormat.format(Date(startTimeMillis))}"
        binding.btnPickEndTime.text = "Kết thúc:\n${dateTimeFormat.format(Date(endTimeMillis))}"
    }

    // ==================== SPEAKERS BUILDER ====================

    private fun setupSpeakersSection() {
        binding.btnAddSpeaker.setOnClickListener {
            showSpeakerDialog(editIndex = null)
        }
    }

    private fun showSpeakerDialog(editIndex: Int?) {
        val existing = editIndex?.let { speakers.getOrNull(it) }
        val ctx = requireContext()
        val container = createDialogContainer()

        val etFullName = addDialogTextField(container, "Họ tên diễn giả *", existing?.fullName.orEmpty())
        val etTitleOrg = addDialogTextField(container, "Chức vụ / Đơn vị (VD: CTO FPT Software)", existing?.titleOrg.orEmpty())
        val etRole = addDialogTextField(container, "Vai trò (VD: Diễn giả chính, Khách mời)", existing?.role ?: "Diễn giả chính")
        val etBio = addDialogTextField(
            container,
            "Giới thiệu ngắn (tùy chọn)",
            existing?.bio.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        )
        etBio.minLines = 2

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editIndex == null) "Thêm diễn giả" else "Chỉnh sửa diễn giả")
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val name = etFullName.text?.toString()?.trim().orEmpty()
                if (name.isBlank()) {
                    Toast.makeText(ctx, "Vui lòng nhập họ tên diễn giả", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val titleOrg = etTitleOrg.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
                val role = etRole.text?.toString()?.trim().orEmpty().ifBlank { "Diễn giả" }
                val bio = etBio.text?.toString()?.trim()?.takeIf { it.isNotBlank() }

                val item = CreateSpeakerInputDto(
                    fullName = name,
                    titleOrg = titleOrg,
                    bio = bio,
                    role = role
                )
                if (editIndex != null) {
                    speakers[editIndex] = item
                } else {
                    speakers.add(item)
                }
                renderSpeakersList()
            }
            .show()
    }

    private fun renderSpeakersList() {
        binding.tvSpeakersHeader.text = "3. Diễn giả & Khách mời (${speakers.size})"
        binding.tvSpeakersEmpty.visibility = if (speakers.isEmpty()) View.VISIBLE else View.GONE
        binding.layoutSpeakersList.removeAllViews()

        speakers.forEachIndexed { idx, sp ->
            val subParts = listOfNotNull(
                sp.role.takeIf { it.isNotBlank() },
                sp.titleOrg?.takeIf { it.isNotBlank() },
                sp.bio?.takeIf { it.isNotBlank() }
            )
            val row = buildEditableRowCard(
                title = sp.fullName,
                subtitle = subParts.joinToString(" • ").ifBlank { "Diễn giả sự kiện" },
                onEdit = { showSpeakerDialog(idx) },
                onDelete = {
                    speakers.removeAt(idx)
                    renderSpeakersList()
                }
            )
            binding.layoutSpeakersList.addView(row)
        }
    }

    // ==================== SESSIONS BUILDER ====================

    private fun setupSessionsSection() {
        binding.btnAddSession.setOnClickListener {
            showSessionDialog(editIndex = null)
        }
    }

    private fun showSessionDialog(editIndex: Int?) {
        val existing = editIndex?.let { sessions.getOrNull(it) }
        val ctx = requireContext()
        val container = createDialogContainer()

        val defaultSpeaker = existing?.speaker
            ?: speakers.firstOrNull()?.fullName
            ?: "Ban tổ chức"
        val etTitle = addDialogTextField(container, "Tên phiên / nội dung *", existing?.title.orEmpty())
        val etSpeaker = addDialogTextField(container, "Diễn giả", defaultSpeaker)
        val etRoom = addDialogTextField(container, "Phòng / Khu vực", existing?.room ?: "Hội trường chính")

        val defaultOffsetMin = if (existing != null) {
            TimeUnit.MILLISECONDS.toMinutes(existing.startTimeMillis - startTimeMillis).coerceAtLeast(0L)
        } else {
            (sessions.size * 60L)
        }
        val defaultDurationMin = if (existing != null) {
            TimeUnit.MILLISECONDS.toMinutes(existing.endTimeMillis - existing.startTimeMillis).coerceAtLeast(15L)
        } else {
            60L
        }

        val etOffset = addDialogTextField(
            container,
            "Bắt đầu sau giờ khai mạc (phút)",
            defaultOffsetMin.toString(),
            InputType.TYPE_CLASS_NUMBER
        )
        val etDuration = addDialogTextField(
            container,
            "Thời lượng phiên (phút)",
            defaultDurationMin.toString(),
            InputType.TYPE_CLASS_NUMBER
        )
        val switchMandatory = MaterialSwitch(ctx).apply {
            text = "Phiên bắt buộc tham dự"
            isChecked = existing?.isMandatory ?: (sessions.isEmpty())
            setPadding(0, dp(8), 0, 0)
        }
        container.addView(switchMandatory)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editIndex == null) "Thêm phiên lịch trình" else "Chỉnh sửa phiên")
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val title = etTitle.text?.toString()?.trim().orEmpty()
                if (title.isBlank()) {
                    Toast.makeText(ctx, "Vui lòng nhập tên phiên", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val speaker = etSpeaker.text?.toString()?.trim().orEmpty().ifBlank { "Ban tổ chức" }
                val room = etRoom.text?.toString()?.trim().orEmpty().ifBlank { "Hội trường chính" }
                val offsetMin = etOffset.text?.toString()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val durMin = etDuration.text?.toString()?.toLongOrNull()?.coerceAtLeast(15L) ?: 60L
                val sStart = startTimeMillis + TimeUnit.MINUTES.toMillis(offsetMin)
                val sEnd = sStart + TimeUnit.MINUTES.toMillis(durMin)

                val item = CreateSessionInputDto(
                    title = title,
                    speaker = speaker,
                    room = room,
                    startTimeMillis = sStart,
                    endTimeMillis = sEnd,
                    isMandatory = switchMandatory.isChecked
                )
                if (editIndex != null) {
                    sessions[editIndex] = item
                } else {
                    sessions.add(item)
                }
                renderSessionsList()
            }
            .show()
    }

    private fun renderSessionsList() {
        binding.tvSessionsHeader.text = "5. Lịch trình phiên (${sessions.size})"
        binding.tvSessionsEmpty.visibility = if (sessions.isEmpty()) View.VISIBLE else View.GONE
        binding.layoutSessionsList.removeAllViews()

        sessions.forEachIndexed { idx, s ->
            val timeRange = "${timeOnlyFormat.format(Date(s.startTimeMillis))} - ${timeOnlyFormat.format(Date(s.endTimeMillis))}"
            val badge = if (s.isMandatory) " • Bắt buộc" else ""
            val row = buildEditableRowCard(
                title = s.title,
                subtitle = "$timeRange • ${s.room} • ${s.speaker}$badge",
                onEdit = { showSessionDialog(idx) },
                onDelete = {
                    sessions.removeAt(idx)
                    renderSessionsList()
                }
            )
            binding.layoutSessionsList.addView(row)
        }
    }

    // ==================== MAP MARKERS BUILDER ====================

    private fun setupMapSection() {
        binding.floorPlanPreview.setOnFloorTapListener { xPct, yPct ->
            showMapMarkerDialog(editIndex = null, prefillX = xPct, prefillY = yPct)
        }

        binding.floorPlanPreview.setOnMarkerSelectedListener { tapped ->
            val idx = mapMarkers.indexOfFirst { it.title == tapped.title }
            if (idx >= 0) {
                showMapMarkerDialog(editIndex = idx)
            }
        }

        binding.btnAddMapMarker.setOnClickListener {
            showMapMarkerDialog(editIndex = null)
        }

        binding.btnPresetMapMarkers.setOnClickListener {
            val presets = listOf(
                CreateMapMarkerInputDto("Sân khấu chính", "STAGE", 0.50, 0.22, "Khai mạc & Keynote chính"),
                CreateMapMarkerInputDto("Phòng Hội thảo A1", "ROOM", 0.22, 0.48, "Workshop chuyên đề"),
                CreateMapMarkerInputDto("Khu Triển lãm & Demo", "BOOTH", 0.78, 0.48, "Trải nghiệm sản phẩm & Gian hàng"),
                CreateMapMarkerInputDto("Quầy Check-in & Hỗ trợ", "SUPPORT", 0.50, 0.78, "Quét QR vé & phát tài liệu"),
                CreateMapMarkerInputDto("Khu Cà phê & Tea-break", "FOOD", 0.22, 0.78, "Phục vụ nước uống & đồ ăn nhẹ")
            )
            var added = 0
            presets.forEach { preset ->
                if (mapMarkers.none { it.title.equals(preset.title, ignoreCase = true) }) {
                    mapMarkers.add(preset)
                    added++
                }
            }
            renderMapMarkersList()
            Toast.makeText(
                requireContext(),
                if (added > 0) "Đã thêm $added điểm mẫu lên sơ đồ 2D!" else "Các điểm mẫu đã có sẵn trên bản đồ.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun showMapMarkerDialog(
        editIndex: Int?,
        prefillX: Double? = null,
        prefillY: Double? = null
    ) {
        val existing = editIndex?.let { mapMarkers.getOrNull(it) }
        val ctx = requireContext()
        val container = createDialogContainer()

        val lblType = TextView(ctx).apply {
            text = "Loại khu vực / điểm bản đồ"
            textSize = 12f
            setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_variant))
        }
        container.addView(lblType)

        val spinner = Spinner(ctx).apply {
            val labels = markerTypes.map { it.second }
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, labels)
            val selectedPos = markerTypes.indexOfFirst {
                it.first.equals(existing?.markerType ?: "ROOM", ignoreCase = true)
            }.coerceAtLeast(0)
            setSelection(selectedPos)
        }
        container.addView(spinner)

        val etTitle = addDialogTextField(container, "Tên điểm trên bản đồ *", existing?.title.orEmpty())
        val etActivity = addDialogTextField(
            container,
            "Hoạt động đang diễn ra",
            existing?.currentActivity ?: "Đang mở cửa đón khách"
        )

        val initX = ((existing?.xPercent ?: prefillX ?: 0.50) * 100).toInt().coerceIn(5, 95)
        val initY = ((existing?.yPercent ?: prefillY ?: 0.50) * 100).toInt().coerceIn(8, 92)

        val rowCoord = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val etX = addDialogTextField(rowCoord, "Tọa độ X (%)", initX.toString(), InputType.TYPE_CLASS_NUMBER, weight = 1f)
        val etY = addDialogTextField(rowCoord, "Tọa độ Y (%)", initY.toString(), InputType.TYPE_CLASS_NUMBER, weight = 1f)
        container.addView(rowCoord)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editIndex == null) "Thêm điểm sơ đồ 2D" else "Chỉnh sửa điểm bản đồ")
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val title = etTitle.text?.toString()?.trim().orEmpty()
                if (title.isBlank()) {
                    Toast.makeText(ctx, "Vui lòng nhập tên điểm bản đồ", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val typeCode = markerTypes[spinner.selectedItemPosition].first
                val xPct = (etX.text?.toString()?.toDoubleOrNull() ?: 50.0).coerceIn(5.0, 95.0) / 100.0
                val yPct = (etY.text?.toString()?.toDoubleOrNull() ?: 50.0).coerceIn(8.0, 92.0) / 100.0
                val activity = etActivity.text?.toString()?.trim().orEmpty().ifBlank { "Đang mở cửa" }

                val item = CreateMapMarkerInputDto(
                    title = title,
                    markerType = typeCode,
                    xPercent = xPct,
                    yPercent = yPct,
                    currentActivity = activity
                )
                if (editIndex != null) {
                    mapMarkers[editIndex] = item
                } else {
                    mapMarkers.add(item)
                }
                renderMapMarkersList()
            }
            .show()
    }

    private fun renderMapMarkersList() {
        binding.tvMapMarkersHeader.text = "6. Sơ đồ mặt bằng 2D (${mapMarkers.size} điểm)"
        binding.tvMapMarkersEmpty.visibility = if (mapMarkers.isEmpty()) View.VISIBLE else View.GONE

        val locationName = binding.etEventLocation.text?.toString()?.trim().orEmpty()
        if (locationName.isNotBlank()) {
            binding.floorPlanPreview.setVenueTitle(locationName.uppercase(Locale.getDefault()).take(36))
        }
        val previewModels = mapMarkers.mapIndexed { idx, m ->
            MapMarkerModel(
                id = "draft_marker_$idx",
                title = m.title,
                category = m.markerType,
                xPercent = m.xPercent.toFloat(),
                yPercent = m.yPercent.toFloat(),
                currentActivity = m.currentActivity
            )
        }
        binding.floorPlanPreview.setMarkers(previewModels)

        binding.layoutMapMarkersList.removeAllViews()
        mapMarkers.forEachIndexed { idx, m ->
            val typeLabel = VenueFloorPlanView.vietnameseCategoryLabel(m.markerType)
            val coords = "X:${(m.xPercent * 100).toInt()}% • Y:${(m.yPercent * 100).toInt()}%"
            val row = buildEditableRowCard(
                title = m.title,
                subtitle = "$typeLabel ($coords) — ${m.currentActivity}",
                onEdit = { showMapMarkerDialog(idx) },
                onDelete = {
                    mapMarkers.removeAt(idx)
                    renderMapMarkersList()
                }
            )
            binding.layoutMapMarkersList.addView(row)
        }
    }

    // ==================== FAQS BUILDER ====================

    private fun setupFaqsSection() {
        binding.btnAddFaq.setOnClickListener {
            showFaqDialog(editIndex = null)
        }

        binding.btnPresetFaqs.setOnClickListener {
            val loc = binding.etEventLocation.text?.toString()?.trim().orEmpty().ifBlank { "địa điểm tổ chức" }
            val startStr = dateTimeFormat.format(Date(startTimeMillis))
            val req = binding.etEventRequirements.text?.toString()?.trim().orEmpty()
                .ifBlank { "mang theo vé QR trên ứng dụng Smart Event Hub" }
            val presets = listOf(
                CreateFaqInputDto(
                    category = "Thời gian & Địa điểm",
                    question = "Sự kiện diễn ra khi nào và ở đâu?",
                    answer = "Sự kiện bắt đầu lúc $startStr tại $loc."
                ),
                CreateFaqInputDto(
                    category = "Vé & Check-in",
                    question = "Tôi cần chuẩn bị gì để check-in?",
                    answer = "Bạn chỉ cần mở mục Sự kiện của tôi trong app để lấy mã QR vé điện tử. Lưu ý: $req"
                ),
                CreateFaqInputDto(
                    category = "Quyền lợi",
                    question = "Tham gia sự kiện có được cấp chứng nhận hoặc quà không?",
                    answer = "Người tham dự hoàn thành check-in và các nhiệm vụ (Quest) tại sự kiện sẽ nhận điểm tích lũy, huy hiệu và kỷ niệm điện tử trong mục Event Memory."
                )
            )
            var added = 0
            presets.forEach { preset ->
                if (faqs.none { it.question.equals(preset.question, ignoreCase = true) }) {
                    faqs.add(preset)
                    added++
                }
            }
            renderFaqsList()
            Toast.makeText(
                requireContext(),
                if (added > 0) "Đã thêm $added câu hỏi mẫu cho Trợ lý AI!" else "Các câu hỏi mẫu đã tồn tại.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun showFaqDialog(editIndex: Int?) {
        val existing = editIndex?.let { faqs.getOrNull(it) }
        val ctx = requireContext()
        val container = createDialogContainer()

        val etCategory = addDialogTextField(
            container,
            "Chủ đề (VD: Vé & Check-in, Lịch trình, Quyền lợi)",
            existing?.category ?: "Thông tin sự kiện"
        )
        val etQuestion = addDialogTextField(container, "Câu hỏi thường gặp *", existing?.question.orEmpty())
        val etAnswer = addDialogTextField(
            container,
            "Câu trả lời chi tiết cho Trợ lý AI *",
            existing?.answer.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        )
        etAnswer.minLines = 3

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editIndex == null) "Thêm câu hỏi FAQ" else "Chỉnh sửa câu hỏi FAQ")
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val q = etQuestion.text?.toString()?.trim().orEmpty()
                val a = etAnswer.text?.toString()?.trim().orEmpty()
                if (q.isBlank() || a.isBlank()) {
                    Toast.makeText(ctx, "Vui lòng nhập đầy đủ cả câu hỏi và câu trả lời", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val cat = etCategory.text?.toString()?.trim().orEmpty().ifBlank { "Thông tin sự kiện" }
                val item = CreateFaqInputDto(category = cat, question = q, answer = a)
                if (editIndex != null) {
                    faqs[editIndex] = item
                } else {
                    faqs.add(item)
                }
                renderFaqsList()
            }
            .show()
    }

    private fun renderFaqsList() {
        binding.tvFaqsHeader.text = "7. Câu hỏi thường gặp (FAQ cho Trợ lý AI: ${faqs.size})"
        binding.tvFaqsEmpty.visibility = if (faqs.isEmpty()) View.VISIBLE else View.GONE
        binding.layoutFaqsList.removeAllViews()

        faqs.forEachIndexed { idx, f ->
            val row = buildEditableRowCard(
                title = "Q: ${f.question}",
                subtitle = "A: ${f.answer}",
                onEdit = { showFaqDialog(idx) },
                onDelete = {
                    faqs.removeAt(idx)
                    renderFaqsList()
                }
            )
            binding.layoutFaqsList.addView(row)
        }
    }

    // ==================== LOAD & SAVE ====================

    private fun loadExistingEvent(id: String) {
        lifecycleScope.launch {
            try {
                val detailDeferred = async { ApiClient.apiService.getEventDetail(id) }
                val markersDeferred = async { ApiClient.apiService.getMapMarkers(id) }

                val detailRes = detailDeferred.await()
                val markersRes = markersDeferred.await()

                if (!isAdded || _binding == null) return@launch

                val detail = detailRes.body()
                if (detailRes.isSuccessful && detail != null) {
                    with(binding) {
                        toolbar.title = "Chỉnh sửa sự kiện"
                        etEventTitle.setText(detail.title)
                        etEventDesc.setText(detail.description)
                        etEventCategory.setText(detail.category, false)
                        etEventCapacity.setText(detail.capacity.toString())
                        etTicketPrice.setText(detail.ticketPrice.toLong().toString())
                        switchIsFeatured.isChecked = detail.isFeatured
                        etEventLocation.setText(detail.location)
                        switchIsOnline.isChecked = detail.isOnline
                        etEventRequirements.setText(detail.requirements)

                        etCoverUrl.setText(detail.coverUrl.orEmpty())
                        renderCoverPreview(detail.coverUrl)

                        startTimeMillis = detail.startTimeMillis
                        endTimeMillis = detail.endTimeMillis
                        updateDateTimeButtons()

                        switchEnableMap.isChecked = detail.utilities.enableMap
                        switchEnableQuests.isChecked = detail.utilities.enableQuests
                        switchEnableAi.isChecked = detail.utilities.enableAi
                        switchEnableJourney.isChecked = detail.utilities.enableJourney
                        switchEnableSecretMission.isChecked = detail.utilities.enableSecretMission
                        switchEnableCapsule.isChecked = detail.utilities.enableCapsule
                        switchEnableWaitlist.isChecked = detail.utilities.enableWaitlist
                    }

                    speakers.clear()
                    if (detail.speakers.isNotEmpty()) {
                        detail.speakers.forEach { sp ->
                            speakers.add(
                                CreateSpeakerInputDto(
                                    fullName = sp.fullName,
                                    titleOrg = sp.titleOrg,
                                    bio = sp.bio,
                                    role = sp.role
                                )
                            )
                        }
                    } else if (detail.speakerNames.isNotEmpty()) {
                        detail.speakerNames.forEach { rawName ->
                            speakers.add(CreateSpeakerInputDto(fullName = rawName))
                        }
                    }
                    renderSpeakersList()

                    sessions.clear()
                    detail.sessions.forEach { s ->
                        sessions.add(
                            CreateSessionInputDto(
                                title = s.title,
                                speaker = s.speaker,
                                room = s.room,
                                startTimeMillis = s.startTimeMillis,
                                endTimeMillis = s.endTimeMillis,
                                isMandatory = s.isMandatory
                            )
                        )
                    }
                    renderSessionsList()

                    faqs.clear()
                    detail.faqs.forEach { f ->
                        faqs.add(
                            CreateFaqInputDto(
                                category = f.category,
                                question = f.question,
                                answer = f.answer
                            )
                        )
                    }
                    renderFaqsList()
                } else {
                    Snackbar.make(
                        binding.root,
                        ApiClient.extractErrorMessage(detailRes, "Không thể tải chi tiết sự kiện."),
                        Snackbar.LENGTH_LONG
                    ).show()
                }

                val remoteMarkers = if (markersRes.isSuccessful) markersRes.body().orEmpty() else emptyList()
                mapMarkers.clear()
                remoteMarkers.forEach { m ->
                    mapMarkers.add(
                        CreateMapMarkerInputDto(
                            title = m.title,
                            markerType = m.markerType,
                            xPercent = m.xPercent.toDouble(),
                            yPercent = m.yPercent.toDouble(),
                            currentActivity = m.currentActivity
                        )
                    )
                }
                renderMapMarkersList()
            } catch (ex: Exception) {
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, "Lỗi kết nối khi tải sự kiện.", Snackbar.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun setupActionButtons() {
        MotionHelper.applyPressFeedback(binding.btnSaveDraft)
        MotionHelper.applyPressFeedback(binding.btnPublishEvent)

        binding.btnSaveDraft.setOnClickListener {
            ButtonLoadingHelper.showLoading(binding.btnSaveDraft, "Đang lưu...")
            saveEvent(EventStatus.Draft, "Đã lưu bản nháp sự kiện thành công!")
        }

        binding.btnPublishEvent.setOnClickListener {
            ButtonLoadingHelper.showLoading(binding.btnPublishEvent, "Đang công bố...")
            saveEvent(EventStatus.Published, "Đã công bố sự kiện đầy đủ lên hệ thống!")
        }

        binding.btnCloseRegistration.setOnClickListener {
            saveEvent(EventStatus.RegistrationClosed, "Đã đóng đăng ký sự kiện!")
        }

        binding.btnCancelEvent.setOnClickListener {
            saveEvent(EventStatus.Cancelled, "Đã cập nhật trạng thái: Hủy sự kiện!")
        }
    }

    private fun saveEvent(targetStatus: EventStatus, successMessage: String) {
        binding.tilEventTitle.error = null
        binding.tilEventDesc.error = null
        binding.tilEventCapacity.error = null
        binding.tilEventLocation.error = null

        val title = binding.etEventTitle.text?.toString()?.trim().orEmpty()
        val desc = binding.etEventDesc.text?.toString()?.trim().orEmpty()
        val category = binding.etEventCategory.text?.toString()?.trim().orEmpty().ifBlank { "Công nghệ" }
        val capacity = binding.etEventCapacity.text?.toString()?.toIntOrNull() ?: 0
        val ticketPrice = binding.etTicketPrice.text?.toString()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val location = binding.etEventLocation.text?.toString()?.trim().orEmpty()
        val coverUrl = binding.etCoverUrl.text?.toString()?.trim().takeUnless { it.isNullOrBlank() }
        val isOnline = binding.switchIsOnline.isChecked
        val isFeatured = binding.switchIsFeatured.isChecked
        val requirements = binding.etEventRequirements.text?.toString()?.trim().orEmpty()

        var hasError = false
        if (title.isEmpty()) {
            binding.tilEventTitle.error = "Vui lòng nhập tên sự kiện"
            hasError = true
        }
        if (capacity < 1) {
            binding.tilEventCapacity.error = "Sức chứa phải ≥ 1"
            hasError = true
        }
        if (location.isEmpty()) {
            binding.tilEventLocation.error = "Vui lòng nhập địa điểm"
            hasError = true
        }
        if (endTimeMillis <= startTimeMillis) {
            Snackbar.make(binding.root, "Thời gian kết thúc phải lớn hơn thời gian bắt đầu", Snackbar.LENGTH_SHORT).show()
            hasError = true
        }
        if (hasError) {
            resetActionButtons()
            return
        }

        val statusWire = when (targetStatus) {
            EventStatus.Draft -> "DRAFT"
            EventStatus.Published -> "PUBLISHED"
            EventStatus.RegistrationClosed -> "REGISTRATION_CLOSED"
            EventStatus.Ongoing -> "ONGOING"
            EventStatus.Completed -> "COMPLETED"
            EventStatus.Cancelled -> "CANCELLED"
        }

        val utilities = EventUtilitiesDto(
            enableMap = binding.switchEnableMap.isChecked,
            enableQuests = binding.switchEnableQuests.isChecked,
            enableAi = binding.switchEnableAi.isChecked,
            enableCapsule = binding.switchEnableCapsule.isChecked,
            enableJourney = binding.switchEnableJourney.isChecked,
            enableSecretMission = binding.switchEnableSecretMission.isChecked,
            enableWaitlist = binding.switchEnableWaitlist.isChecked
        )

        val request = CreateEventRequestDto(
            title = title,
            description = desc,
            category = category,
            coverUrl = coverUrl,
            location = location,
            isOnline = isOnline,
            startTimeMillis = startTimeMillis,
            endTimeMillis = endTimeMillis,
            capacity = capacity,
            ticketPrice = ticketPrice,
            status = statusWire,
            isFeatured = isFeatured,
            requirements = requirements,
            speakers = speakers.toList(),
            sessions = sessions.toList(),
            utilities = utilities,
            faqs = faqs.toList(),
            mapMarkers = mapMarkers.toList()
        )

        lifecycleScope.launch {
            try {
                val res = if (eventId != null) {
                    ApiClient.apiService.updateEvent(eventId!!, request)
                } else {
                    ApiClient.apiService.createEvent(request)
                }

                if (!isAdded || _binding == null) return@launch

                if (res.isSuccessful && res.body() != null) {
                    Toast.makeText(requireContext(), successMessage, Toast.LENGTH_SHORT).show()
                    findNavController().navigateUp()
                } else {
                    resetActionButtons()
                    val msg = ApiClient.extractErrorMessage(res, "Không thể lưu sự kiện. Vui lòng kiểm tra lại thông tin.")
                    Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                }
            } catch (ex: Exception) {
                if (isAdded && _binding != null) {
                    resetActionButtons()
                    Snackbar.make(binding.root, "Lỗi kết nối máy chủ: ${ex.localizedMessage ?: "Thử lại sau"}", Snackbar.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun resetActionButtons() {
        ButtonLoadingHelper.hideLoading(binding.btnSaveDraft)
        ButtonLoadingHelper.hideLoading(binding.btnPublishEvent)
    }

    // ==================== UI HELPERS ====================

    private fun createDialogContainer(): LinearLayout {
        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
    }

    private fun addDialogTextField(
        parent: ViewGroup,
        hintText: String,
        initialValue: String,
        inputTypeFlags: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
        weight: Float? = null
    ): TextInputEditText {
        val ctx = requireContext()
        val til = TextInputLayout(ctx).apply {
            hint = hintText
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            layoutParams = if (weight != null) {
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
                    topMargin = dp(8)
                    marginEnd = dp(4)
                }
            } else {
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(8)
                }
            }
        }
        val et = TextInputEditText(til.context).apply {
            setText(initialValue)
            inputType = inputTypeFlags
        }
        til.addView(et)
        parent.addView(til)
        return et
    }

    private fun buildEditableRowCard(
        title: String,
        subtitle: String,
        onEdit: () -> Unit,
        onDelete: () -> Unit
    ): View {
        val ctx = requireContext()
        val card = MaterialCardView(ctx).apply {
            radius = dp(10).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = ContextCompat.getColor(ctx, R.color.border_stroke)
            setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.surface_variant))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
            setOnClickListener { onEdit() }
        }

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(8), dp(10))
        }

        val textCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvTitle = TextView(ctx).apply {
            text = title
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.on_surface))
        }

        val tvSubtitle = TextView(ctx).apply {
            text = subtitle
            textSize = 12f
            setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_variant))
            setPadding(0, dp(2), 0, 0)
        }

        textCol.addView(tvTitle)
        textCol.addView(tvSubtitle)

        val btnDelete = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Xóa"
            textSize = 11f
            minHeight = dp(32)
            minimumHeight = dp(32)
            minWidth = dp(48)
            minimumWidth = dp(48)
            setPadding(dp(8), 0, dp(8), 0)
            setTextColor(ContextCompat.getColor(ctx, R.color.status_error))
            setOnClickListener { onDelete() }
        }

        row.addView(textCol)
        row.addView(btnDelete)
        card.addView(row)
        return card
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
