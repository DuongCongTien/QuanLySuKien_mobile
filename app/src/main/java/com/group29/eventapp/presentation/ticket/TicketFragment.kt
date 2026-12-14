package com.group29.eventapp.presentation.ticket

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.group29.eventapp.R
import com.group29.eventapp.common.DateTimeUtils
import com.group29.eventapp.common.EventVisualHelper
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.CheckInStatus
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.databinding.FragmentTicketBinding
import kotlinx.coroutines.launch

class TicketFragment : Fragment() {

    private var _binding: FragmentTicketBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TicketViewModel by viewModels()

    private var eventId: String? = null
    private var ticketCode: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        eventId = arguments?.getString("eventId")
        ticketCode = arguments?.getString("ticketCode")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTicketBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigate(R.id.homeFragment)
            }
        }

        binding.btnBackToEvent.setOnClickListener {
            if (!findNavController().popBackStack(R.id.eventDetailFragment, false)) {
                if (eventId != null) {
                    val bundle = bundleOf("eventId" to eventId)
                    findNavController().navigate(R.id.eventDetailFragment, bundle)
                } else {
                    if (!findNavController().popBackStack()) {
                        findNavController().navigate(R.id.homeFragment)
                    }
                }
            }
        }

        binding.btnBackToHome.setOnClickListener {
            if (!findNavController().popBackStack(R.id.homeFragment, false)) {
                findNavController().navigate(R.id.homeFragment)
            }
        }

        binding.includeError.btnRetry.setOnClickListener {
            viewModel.loadTicket(eventId, ticketCode)
        }

        // Tương tác chạm nút
        MotionHelper.applyPressFeedback(binding.btnBackToEvent)
        MotionHelper.applyPressFeedback(binding.btnBackToHome)
        MotionHelper.apply3DTilt(binding.cardTicket, maxTiltDegree = 2.0f)

        observeData()
        viewModel.loadTicket(eventId, ticketCode)
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.includeLoading.layoutLoadingRoot.visibility = View.VISIBLE
                            binding.includeError.layoutErrorRoot.visibility = View.GONE
                            MotionHelper.startSkeletonShimmer(binding.includeLoading.layoutLoadingRoot)
                        }
                        is UiState.Success -> {
                            binding.includeLoading.layoutLoadingRoot.visibility = View.GONE
                            binding.includeError.layoutErrorRoot.visibility = View.GONE
                            val event = state.data.event
                            val reg = state.data.registration
                            eventId = event.id

                            // Reveal animation nhẹ cho vé
                            MotionHelper.fadeInStaggered(listOf(binding.cardTicket))

                            with(binding) {
                                EventVisualHelper.bindEventCover(ivTicketCover, event.coverUrl, event.category)
                                tvTicketEventCategory.text = "${event.category} • Vé tham dự chính thức"
                                tvTicketEventTitle.text = event.title
                                tvTicketTime.text = "${DateTimeUtils.formatDateTime(event.startTime)} - ${DateTimeUtils.formatDateTime(event.endTime)}"
                                tvTicketLocation.text = if (event.isOnline) "Trực tuyến" else event.location
                                tvTicketAttendeeName.text = reg.userName
                                tvTicketCodeNumber.text = reg.ticketCode
                                loadQrPngImage(reg.id)

                                if (reg.checkInStatus == CheckInStatus.CheckedIn) {
                                    val checkInTimeStr = reg.checkInAt?.let { " (${DateTimeUtils.formatTimeOnly(it)})" } ?: ""
                                    tvTicketCheckInStatus.text = "Đã check-in$checkInTimeStr"
                                    tvTicketCheckInStatus.setBackgroundResource(R.drawable.bg_chip_status_success)
                                    tvTicketCheckInStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_success))
                                    MotionHelper.popCelebration(tvTicketCheckInStatus)
                                    MotionHelper.triggerCelebration(binding.root)
                                } else {
                                    tvTicketCheckInStatus.text = "Chưa check-in"
                                    tvTicketCheckInStatus.setBackgroundResource(R.drawable.bg_chip_status_info)
                                    tvTicketCheckInStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_info))
                                }
                            }
                        }
                        is UiState.Empty -> {
                            binding.includeLoading.layoutLoadingRoot.visibility = View.GONE
                            binding.includeError.layoutErrorRoot.visibility = View.GONE
                        }
                        is UiState.Error -> {
                            binding.includeLoading.layoutLoadingRoot.visibility = View.GONE
                            binding.includeError.layoutErrorRoot.visibility = View.VISIBLE
                            binding.includeError.tvErrorMessage.text = state.message
                        }
                    }
                }
            }
        }
    }

    private fun loadQrPngImage(registrationId: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = ApiClient.fetchBinary("api/v1/registrations/$registrationId/qr.png?size=512")
            if (bytes != null && _binding != null) {
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bitmap != null) {
                    binding.ivQrCode.setImageBitmap(bitmap)
                    MotionHelper.popCelebration(binding.ivQrCode)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
