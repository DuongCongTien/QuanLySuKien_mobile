package com.group29.eventapp.presentation.map

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.group29.eventapp.R
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.model.MapMarkerModel
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.data.remote.UpsertMapMarkerRequestDto
import com.group29.eventapp.databinding.DialogMapMarkerDetailBinding
import com.group29.eventapp.databinding.FragmentLiveMapBinding
import kotlinx.coroutines.launch

class LiveMapFragment : Fragment() {

    private var _binding: FragmentLiveMapBinding? = null
    private val binding get() = _binding!!

    private var currentEventId: String = "event_2"
    private var allMarkers: List<MapMarkerModel> = emptyList()
    private var activeFilterType: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLiveMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigateUp()
            }
        }

        currentEventId = arguments?.getString("eventId") ?: "event_2"

        binding.venueFloorPlanView.setVenueTitle(
            when (currentEventId) {
                "event_1" -> "SƠ ĐỒ ARIYANA — TECH SUMMIT 2026"
                "event_4" -> "SƠ ĐỒ MƯỜNG THANH — WORKSHOP HỆ THỐNG"
                "event_5" -> "SƠ ĐỒ KHÔNG GIAN SÁNG TẠO — DIỄN ĐÀN SV"
                "event_8" -> "SƠ ĐỒ WORKSHOP PHỎNG VẤN & CV IT"
                else -> "SƠ ĐỒ MẶT BẰNG TRUNG TÂM SỰ KIỆN"
            }
        )

        binding.venueFloorPlanView.setOnMarkerSelectedListener { marker ->
            binding.tvMapHint.text = "Đang chỉ đường tới: ${marker.title} (${VenueFloorPlanView.vietnameseCategoryLabel(marker.category)})"
            showMarkerBottomSheet(marker)
        }

        setupLegendFilterChips()

        if (SessionManager.isOrganizer()) {
            binding.fabAddMarker.visibility = View.VISIBLE
            binding.fabAddMarker.setOnClickListener {
                showUpsertMarkerDialog(existing = null)
            }
        } else {
            binding.fabAddMarker.visibility = View.GONE
        }

        loadMarkers()
    }

    private fun setupLegendFilterChips() {
        val chipTypeMap = mapOf(
            R.id.chipLegendStage to "STAGE",
            R.id.chipLegendRooms to "ROOM",
            R.id.chipLegendBooths to "BOOTH",
            R.id.chipLegendFood to "FOOD",
            R.id.chipLegendWc to "WC",
            R.id.chipLegendHelp to "SUPPORT",
            R.id.chipLegendExit to "EXIT"
        )

        binding.chipGroupLegend.setOnCheckedStateChangeListener { _, checkedIds ->
            val checkedId = checkedIds.firstOrNull()
            activeFilterType = checkedId?.let { chipTypeMap[it] }
            binding.venueFloorPlanView.setCategoryFilter(activeFilterType)
            renderMarkerList(filteredMarkers())
        }
    }

    private fun filteredMarkers(): List<MapMarkerModel> {
        val filter = activeFilterType ?: return allMarkers
        return allMarkers.filter { VenueFloorPlanView.normalizeType(it.category) == filter }
    }

    private fun loadMarkers() {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                val res = ApiClient.apiService.getMapMarkers(currentEventId)
                if (res.isSuccessful && res.body() != null && _binding != null) {
                    allMarkers = res.body()!!.map { it.toModel() }
                    binding.venueFloorPlanView.setMarkers(allMarkers)
                    renderMarkerList(filteredMarkers())
                }
            }
        }
    }

    private fun renderMarkerList(markers: List<MapMarkerModel>) {
        if (_binding == null) return
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        binding.layoutMarkerList.removeAllViews()
        if (markers.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Chưa có điểm bản đồ nào trong danh mục này."
                textSize = 13f
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface_variant))
                setPadding(dp(8), dp(12), dp(8), dp(12))
            }
            binding.layoutMarkerList.addView(emptyTv)
            return
        }

        markers.forEach { marker ->
            val accentColor = VenueFloorPlanView.colorForType(marker.category)
            val card = MaterialCardView(requireContext()).apply {
                radius = dp(14).toFloat()
                strokeWidth = dp(1)
                setStrokeColor(ContextCompat.getColor(requireContext(), R.color.color_outline))
                setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.surface_card))
                cardElevation = dp(1).toFloat()
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 0, dp(10))
                }

                val row = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }

                // Color-coded circular pin badge
                val badge = TextView(requireContext()).apply {
                    text = VenueFloorPlanView.glyphForType(marker.category)
                    textSize = 13f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    paint.isFakeBoldText = true
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(accentColor)
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                        marginEnd = dp(12)
                    }
                }

                val textCol = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val title = TextView(requireContext()).apply {
                    text = marker.title
                    textSize = 14.5f
                    setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface))
                    paint.isFakeBoldText = true
                }

                val categoryTag = TextView(requireContext()).apply {
                    text = VenueFloorPlanView.vietnameseCategoryLabel(marker.category)
                    textSize = 11.5f
                    setTextColor(accentColor)
                    paint.isFakeBoldText = true
                    setPadding(0, dp(2), 0, 0)
                }

                val activity = TextView(requireContext()).apply {
                    text = marker.currentActivity
                    textSize = 12.5f
                    setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface_variant))
                    setPadding(0, dp(3), 0, 0)
                }

                textCol.addView(title)
                textCol.addView(categoryTag)
                textCol.addView(activity)

                row.addView(badge)
                row.addView(textCol)
                addView(row)

                MotionHelper.applyPressFeedback(this)
                setOnClickListener {
                    binding.venueFloorPlanView.selectMarker(marker.id)
                    binding.tvMapHint.text = "Đang chỉ đường tới: ${marker.title} (${VenueFloorPlanView.vietnameseCategoryLabel(marker.category)})"
                    binding.scrollLiveMap.smoothScrollTo(0, 0)
                    showMarkerBottomSheet(marker)
                }
            }
            binding.layoutMarkerList.addView(card)
        }
    }

    private fun showMarkerBottomSheet(marker: MapMarkerModel) {
        val dialog = BottomSheetDialog(requireContext())
        val dialogBinding = DialogMapMarkerDetailBinding.inflate(layoutInflater)
        dialog.setContentView(dialogBinding.root)

        dialogBinding.tvMarkerTitle.text = marker.title
        dialogBinding.chipCategory.text = VenueFloorPlanView.vietnameseCategoryLabel(marker.category)
        dialogBinding.tvMarkerActivity.text = marker.currentActivity

        dialogBinding.btnCloseDialog.setOnClickListener {
            dialog.dismiss()
        }

        if (SessionManager.isOrganizer()) {
            val rootLayout = dialogBinding.root as? LinearLayout
            if (rootLayout != null) {
                val actionRow = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 16, 0, 0)
                }
                val btnEdit = MaterialButton(requireContext()).apply {
                    text = "Sửa điểm"
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = 8
                    }
                    setOnClickListener {
                        dialog.dismiss()
                        showUpsertMarkerDialog(existing = marker)
                    }
                }
                val btnDelete = MaterialButton(
                    requireContext(),
                    null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle
                ).apply {
                    text = "Xóa điểm"
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = 8
                    }
                    setTextColor(ContextCompat.getColor(requireContext(), R.color.status_error))
                    setOnClickListener {
                        dialog.dismiss()
                        confirmDeleteMarker(marker)
                    }
                }
                actionRow.addView(btnEdit)
                actionRow.addView(btnDelete)
                rootLayout.addView(actionRow)
            }
        }

        dialog.show()
    }

    private fun showUpsertMarkerDialog(existing: MapMarkerModel?) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etTitle = EditText(requireContext()).apply {
            hint = "Tên điểm bản đồ (VD: Gian hàng AI)"
            setText(existing?.title.orEmpty())
        }
        val markerTypes = listOf("STAGE", "ROOM", "BOOTH", "FOOD", "WC", "SUPPORT", "EXIT")
        val spinnerType = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, markerTypes)
            val preIdx = markerTypes.indexOfFirst { it.equals(existing?.category, ignoreCase = true) }
            if (preIdx >= 0) setSelection(preIdx)
        }
        val etX = EditText(requireContext()).apply {
            hint = "Tọa độ X (0.0 đến 1.0)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.xPercent?.toString() ?: "0.5")
        }
        val etY = EditText(requireContext()).apply {
            hint = "Tọa độ Y (0.0 đến 1.0)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.yPercent?.toString() ?: "0.5")
        }
        val etActivity = EditText(requireContext()).apply {
            hint = "Hoạt động hiện tại"
            setText(existing?.currentActivity.orEmpty())
        }

        container.addView(etTitle)
        container.addView(spinnerType)
        container.addView(etX)
        container.addView(etY)
        container.addView(etActivity)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existing == null) "Thêm điểm bản đồ" else "Sửa điểm bản đồ")
            .setView(container)
            .setPositiveButton("Lưu") { _, _ ->
                val title = etTitle.text?.toString()?.trim().orEmpty()
                val activity = etActivity.text?.toString()?.trim().orEmpty()
                val x = etX.text?.toString()?.toDoubleOrNull()
                val y = etY.text?.toString()?.toDoubleOrNull()
                val type = markerTypes[spinnerType.selectedItemPosition]
                if (title.isEmpty() || activity.isEmpty() || x == null || y == null || x !in 0.0..1.0 || y !in 0.0..1.0) {
                    Toast.makeText(requireContext(), "Vui lòng nhập đầy đủ thông tin và tọa độ trong khoảng 0.0..1.0.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val req = UpsertMapMarkerRequestDto(
                    title = title,
                    markerType = type,
                    xPercent = x,
                    yPercent = y,
                    currentActivity = activity
                )
                viewLifecycleOwner.lifecycleScope.launch {
                    val res = if (existing == null) {
                        ApiClient.apiService.createMapMarker(currentEventId, req)
                    } else {
                        ApiClient.apiService.updateMapMarker(existing.id, req)
                    }
                    if (res.isSuccessful) {
                        Toast.makeText(requireContext(), "Đã lưu điểm bản đồ!", Toast.LENGTH_SHORT).show()
                        loadMarkers()
                    } else {
                        Toast.makeText(requireContext(), ApiClient.extractErrorMessage(res, "Không thể lưu điểm bản đồ."), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun confirmDeleteMarker(marker: MapMarkerModel) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Xóa điểm bản đồ?")
            .setMessage("Bạn chắc chắn muốn xóa \"${marker.title}\"?")
            .setPositiveButton("Xóa") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val res = ApiClient.apiService.deleteMapMarker(marker.id)
                    if (res.isSuccessful) {
                        Toast.makeText(requireContext(), "Đã xóa điểm bản đồ!", Toast.LENGTH_SHORT).show()
                        loadMarkers()
                    } else {
                        Toast.makeText(requireContext(), ApiClient.extractErrorMessage(res, "Không thể xóa điểm bản đồ."), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
