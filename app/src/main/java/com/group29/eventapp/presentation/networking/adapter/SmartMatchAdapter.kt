package com.group29.eventapp.presentation.networking.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.group29.eventapp.R
import com.group29.eventapp.common.EventVisualHelper
import com.group29.eventapp.data.model.ConnectionStatus
import com.group29.eventapp.data.model.NetworkingMatchModel
import com.group29.eventapp.data.remote.ChatRoomSummaryDto
import com.group29.eventapp.databinding.ItemChatRoomCardBinding
import com.group29.eventapp.databinding.ItemInvitationCardBinding
import com.group29.eventapp.databinding.ItemMatchUserCardBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SmartMatchAdapter(
    private val onSendInviteClick: (NetworkingMatchModel) -> Unit,
    private val onMessageClick: (NetworkingMatchModel) -> Unit = {}
) : ListAdapter<NetworkingMatchModel, SmartMatchAdapter.MatchViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MatchViewHolder {
        val binding = ItemMatchUserCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MatchViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MatchViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class MatchViewHolder(private val binding: ItemMatchUserCardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: NetworkingMatchModel) {
            val user = item.user
            val ctx = binding.root.context
            binding.tvUserName.text = user.name
            binding.chipScore.text = "${item.matchScore}% Phù hợp"
            val headlineParts = listOfNotNull(
                user.title.takeIf { it.isNotBlank() },
                user.company.takeIf { it.isNotBlank() }
            ).joinToString(" @ ")
            val emailLine = user.email?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            binding.tvUserHeadline.text = (headlineParts.ifBlank { "Thành viên Smart Event Hub" }) + emailLine
            binding.tvMatchReason.text = item.matchReason
            val bioOrInterests = user.bio.ifBlank {
                if (user.interests.isNotEmpty()) "Sở thích: ${user.interests.joinToString(", ")}" else ""
            }
            binding.tvBio.visibility = if (bioOrInterests.isBlank()) View.GONE else View.VISIBLE
            binding.tvBio.text = bioOrInterests

            when (item.connectionStatus) {
                ConnectionStatus.Pending -> {
                    binding.btnConnect.isEnabled = false
                    binding.btnConnect.text = ctx.getString(R.string.invitation_sent)
                    binding.btnConnect.setBackgroundColor(ContextCompat.getColor(ctx, R.color.disabled_bg))
                }
                ConnectionStatus.Accepted -> {
                    binding.btnConnect.isEnabled = true
                    binding.btnConnect.text = "Nhắn tin"
                    binding.btnConnect.setBackgroundColor(ContextCompat.getColor(ctx, R.color.secondary))
                    binding.btnConnect.setOnClickListener { onMessageClick(item) }
                }
                ConnectionStatus.Declined -> {
                    binding.btnConnect.isEnabled = true
                    binding.btnConnect.text = "Kết nối lại"
                    binding.btnConnect.setBackgroundColor(ContextCompat.getColor(ctx, R.color.primary))
                    binding.btnConnect.setOnClickListener { onSendInviteClick(item) }
                }
                ConnectionStatus.Blocked -> {
                    binding.btnConnect.isEnabled = false
                    binding.btnConnect.text = "Đã chặn"
                    binding.btnConnect.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_error))
                }
                ConnectionStatus.None -> {
                    binding.btnConnect.isEnabled = true
                    binding.btnConnect.text = ctx.getString(R.string.btn_send_invitation)
                    binding.btnConnect.setBackgroundColor(ContextCompat.getColor(ctx, R.color.primary))
                    binding.btnConnect.setOnClickListener { onSendInviteClick(item) }
                }
            }
        }
    }

    companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<NetworkingMatchModel>() {
            override fun areItemsTheSame(oldItem: NetworkingMatchModel, newItem: NetworkingMatchModel): Boolean =
                oldItem.user.id == newItem.user.id

            override fun areContentsTheSame(oldItem: NetworkingMatchModel, newItem: NetworkingMatchModel): Boolean =
                oldItem == newItem
        }
    }
}

class InvitationAdapter(
    private val onAcceptClick: (NetworkingMatchModel) -> Unit,
    private val onDeclineClick: (NetworkingMatchModel) -> Unit
) : ListAdapter<NetworkingMatchModel, InvitationAdapter.InvitationViewHolder>(SmartMatchAdapter.DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): InvitationViewHolder {
        val binding = ItemInvitationCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return InvitationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: InvitationViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class InvitationViewHolder(private val binding: ItemInvitationCardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: NetworkingMatchModel) {
            val user = item.user
            binding.tvUserName.text = user.name
            binding.chipScore.text = "${item.matchScore}% Phù hợp"
            val emailHint = user.email?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            binding.tvUserHeadline.text = "${user.title} @ ${user.company}$emailHint"
            binding.tvMatchReason.text = "Lời mời kết nối: ${item.matchReason}"

            binding.btnAccept.setOnClickListener { onAcceptClick(item) }
            binding.btnDecline.setOnClickListener { onDeclineClick(item) }
        }
    }
}

class ChatRoomListAdapter(
    private val onRoomClick: (ChatRoomSummaryDto) -> Unit,
    private val onRoomLongClick: (ChatRoomSummaryDto) -> Unit = {}
) : ListAdapter<ChatRoomSummaryDto, ChatRoomListAdapter.RoomViewHolder>(ROOM_DIFF) {

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RoomViewHolder {
        val binding = ItemChatRoomCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return RoomViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RoomViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class RoomViewHolder(private val binding: ItemChatRoomCardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(room: ChatRoomSummaryDto) {
            val ctx = binding.root.context
            val isGroup = room.roomType.equals("GROUP", ignoreCase = true)
            val accent = com.group29.eventapp.common.ChatThemePrefs.getAccentColor(ctx)
            binding.tvRoomAvatar.backgroundTintList = android.content.res.ColorStateList.valueOf(accent)
            binding.tvRoomAvatar.text = if (isGroup) "GR" else EventVisualHelper.buildInitials(room.title)
            binding.viewOnlineDot.visibility = if (room.isOnline) View.VISIBLE else View.GONE

            val pinPrefix = if (room.isPinned) "📌 " else ""
            val muteSuffix = if (room.isMuted) " 🔕" else ""
            binding.tvRoomTitle.text = "$pinPrefix${room.title}$muteSuffix"
            binding.tvRoomTime.text = if (room.lastMessageAtMillis > 0L) timeFmt.format(Date(room.lastMessageAtMillis)) else ""
            binding.tvRoomTypeBadge.visibility = if (isGroup) View.VISIBLE else View.GONE
            val codePart = room.roomCode?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            binding.tvRoomTypeBadge.text = "Nhóm (${room.memberCount})$codePart"
            binding.tvRoomLastMessage.text = room.lastMessagePreview.ifBlank { room.subtitle }
            if (room.unreadCount > 0) {
                binding.tvUnreadBadge.visibility = View.VISIBLE
                binding.tvUnreadBadge.text = if (room.unreadCount > 99) "99+" else room.unreadCount.toString()
            } else {
                binding.tvUnreadBadge.visibility = View.GONE
            }
            binding.root.setOnClickListener { onRoomClick(room) }
            binding.root.setOnLongClickListener {
                onRoomLongClick(room)
                true
            }
        }
    }

    companion object {
        val ROOM_DIFF = object : DiffUtil.ItemCallback<ChatRoomSummaryDto>() {
            override fun areItemsTheSame(oldItem: ChatRoomSummaryDto, newItem: ChatRoomSummaryDto): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: ChatRoomSummaryDto, newItem: ChatRoomSummaryDto): Boolean =
                oldItem == newItem
        }
    }
}
