package com.group29.eventapp.presentation.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.tabs.TabLayoutMediator
import com.group29.eventapp.R
import com.group29.eventapp.common.EventVisualHelper
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.EventModel
import com.group29.eventapp.databinding.FragmentHomeBinding
import com.group29.eventapp.presentation.events.adapter.EventListAdapter
import com.group29.eventapp.presentation.events.adapter.FeaturedEventAdapter
import com.group29.eventapp.presentation.events.adapter.RecommendedEventAdapter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HomeViewModel by viewModels()

    private lateinit var featuredAdapter: FeaturedEventAdapter
    private lateinit var recommendedAdapter: RecommendedEventAdapter
    private lateinit var upcomingAdapter: EventListAdapter
    private var featuredTabMediator: TabLayoutMediator? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupAdapters()
        observeData()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSilently()
    }

    private fun setupUI() {
        val userName = SessionManager.currentUserName.value.ifBlank { "bạn" }
        binding.tvGreeting.text = "Xin chào, $userName 👋"
        binding.tvHomeAvatarInitials.text = EventVisualHelper.buildInitials(userName)

        MotionHelper.applyPressFeedback(binding.tvHomeAvatarInitials)
        binding.tvHomeAvatarInitials.setOnClickListener {
            findNavController().navigate(R.id.profileFragment)
        }

        MotionHelper.applyPressFeedback(binding.btnNotification)
        binding.btnNotification.setOnClickListener {
            findNavController().navigate(R.id.notificationFragment)
        }

        MotionHelper.applyPressFeedback(binding.cardSearchTrigger)
        binding.cardSearchTrigger.setOnClickListener {
            findNavController().navigate(R.id.searchFilterFragment)
        }

        // Quick Action Bento Shortcuts (tách riêng theo vai trò Người tham dự / Admin BTC)
        MotionHelper.applyPressFeedback(binding.qaMyTickets)
        MotionHelper.applyPressFeedback(binding.qaAiAssistant)
        MotionHelper.applyPressFeedback(binding.qaSmartMatch)
        MotionHelper.applyPressFeedback(binding.qaCapsules)

        if (SessionManager.isOrganizer()) {
            binding.tvGreetingSubtitle.text = "Quản lý, chỉnh sửa và điều hành các sự kiện của bạn"

            binding.ivQa1Icon.setImageResource(R.drawable.ic_nav_events)
            binding.tvQa1Label.text = "Tạo sự kiện"
            binding.qaMyTickets.setOnClickListener {
                findNavController().navigate(R.id.organizerEventEditorFragment, null, MotionHelper.slideNavOptions())
            }

            binding.ivQa2Icon.setImageResource(R.drawable.ic_nav_scan)
            binding.tvQa2Label.text = "Quét QR"
            binding.qaAiAssistant.setOnClickListener {
                findNavController().navigate(R.id.organizerScannerFragment, null, MotionHelper.slideNavOptions())
            }

            binding.ivQa3Icon.setImageResource(R.drawable.ic_nav_quests)
            binding.tvQa3Label.text = "Nhiệm vụ"
            binding.qaSmartMatch.setOnClickListener {
                findNavController().navigate(R.id.organizerQuestEditorFragment, null, MotionHelper.slideNavOptions())
            }

            binding.ivQa4Icon.setImageResource(R.drawable.ic_nav_dashboard)
            binding.tvQa4Label.text = "Tổng quan"
            binding.qaCapsules.setOnClickListener {
                findNavController().navigate(R.id.organizerDashboardFragment, null, MotionHelper.slideNavOptions())
            }
        } else {
            binding.tvGreetingSubtitle.text = "Khám phá sự kiện nổi bật dành riêng cho bạn"
            binding.qaMyTickets.setOnClickListener {
                findNavController().navigate(R.id.myEventsFragment)
            }
            binding.qaAiAssistant.setOnClickListener {
                findNavController().navigate(R.id.aiAssistantFragment)
            }
            binding.qaSmartMatch.setOnClickListener {
                findNavController().navigate(R.id.smartMatchFragment)
            }
            binding.qaCapsules.setOnClickListener {
                findNavController().navigate(R.id.capsuleVaultFragment)
            }
        }
        MotionHelper.fadeInStaggered(
            listOf(binding.qaMyTickets, binding.qaAiAssistant, binding.qaSmartMatch, binding.qaCapsules),
            baseDelay = 40L
        )

        binding.swipeRefreshHome.setOnRefreshListener {
            viewModel.refresh()
        }

        binding.includeError.btnRetry.setOnClickListener {
            viewModel.refresh()
        }

        binding.chipGroupCategories.setOnCheckedStateChangeListener { group, checkedIds ->
            if (checkedIds.isNotEmpty()) {
                val chip = group.findViewById<Chip>(checkedIds.first())
                val categoryName = chip.text.toString()
                viewModel.setCategory(categoryName)
            }
        }
    }

    private fun setupAdapters() {
        featuredAdapter = FeaturedEventAdapter(emptyList()) { event ->
            navigateToEventDetail(event)
        }
        binding.viewPagerFeatured.adapter = featuredAdapter
        binding.viewPagerFeatured.setPageTransformer { page, position ->
            val absPos = kotlin.math.abs(position).coerceAtMost(1f)
            page.scaleY = 0.94f + (1f - absPos) * 0.06f
            page.alpha = 0.75f + (1f - absPos) * 0.25f
        }
        featuredTabMediator?.detach()
        featuredTabMediator = TabLayoutMediator(binding.tabFeaturedIndicator, binding.viewPagerFeatured) { _, _ -> }
        featuredTabMediator?.attach()

        recommendedAdapter = RecommendedEventAdapter(emptyList()) { event ->
            navigateToEventDetail(event)
        }
        binding.rvRecommendedEvents.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvRecommendedEvents.adapter = recommendedAdapter

        upcomingAdapter = EventListAdapter { event ->
            navigateToEventDetail(event)
        }
        binding.rvUpcomingEvents.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUpcomingEvents.adapter = upcomingAdapter
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    while (true) {
                        delay(30_000L)
                        viewModel.refreshSilently()
                    }
                }
                launch {
                    viewModel.uiState.collect { state ->
                        binding.swipeRefreshHome.isRefreshing = false

                        when (state) {
                            is UiState.Loading -> {
                                binding.includeLoading.layoutLoadingRoot.visibility = View.VISIBLE
                                binding.includeError.layoutErrorRoot.visibility = View.GONE
                                MotionHelper.startSkeletonShimmer(binding.includeLoading.layoutLoadingRoot)
                            }
                            is UiState.Success -> {
                                binding.includeLoading.layoutLoadingRoot.visibility = View.GONE
                                binding.includeError.layoutErrorRoot.visibility = View.GONE

                                featuredAdapter.submitList(state.data.featuredEvents)
                                binding.tabFeaturedIndicator.visibility =
                                    if (state.data.featuredEvents.size > 1) View.VISIBLE else View.GONE
                                recommendedAdapter.submitList(state.data.recommendedEvents)
                                upcomingAdapter.submitList(state.data.upcomingEvents)

                                MotionHelper.fadeInStaggered(
                                    listOf(binding.viewPagerFeatured, binding.rvRecommendedEvents, binding.rvUpcomingEvents)
                                )
                            }
                            is UiState.Empty -> {
                                binding.includeLoading.layoutLoadingRoot.visibility = View.GONE
                                binding.includeError.layoutErrorRoot.visibility = View.GONE
                                featuredAdapter.submitList(emptyList())
                                recommendedAdapter.submitList(emptyList())
                                upcomingAdapter.submitList(emptyList())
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
    }

    private fun navigateToEventDetail(event: EventModel) {
        val bundle = bundleOf("eventId" to event.id)
        findNavController().navigate(R.id.eventDetailFragment, bundle, MotionHelper.slideNavOptions())
    }

    override fun onDestroyView() {
        featuredTabMediator?.detach()
        featuredTabMediator = null
        super.onDestroyView()
        _binding = null
    }
}
