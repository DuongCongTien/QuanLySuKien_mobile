package com.group29.eventapp.presentation.timecapsule

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.group29.eventapp.R
import com.group29.eventapp.common.DateTimeUtils
import com.group29.eventapp.data.model.TimeCapsuleType
import com.group29.eventapp.databinding.FragmentCapsuleCreateBinding
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Calendar
import java.util.concurrent.TimeUnit

class CapsuleCreateFragment : Fragment() {

    private var _binding: FragmentCapsuleCreateBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CapsuleCreateViewModel by viewModels()
    private var selectedUnlockAtMillis: Long = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(3)
    private var selectedAttachmentUris: List<Uri> = emptyList()

    private val pickAttachmentsLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (!uris.isNullOrEmpty()) {
                selectedAttachmentUris = uris.take(5)
                val suffix = if (uris.size > 5) " (tối đa 5 tệp)" else ""
                binding.btnAttachMedia.text = "Đã chọn ${selectedAttachmentUris.size} tệp đính kèm$suffix"
            }
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCapsuleCreateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigateUp()
            }
        }

        binding.etUnlockDate.setText(DateTimeUtils.formatDateOnly(selectedUnlockAtMillis))
        binding.etUnlockDate.setOnClickListener {
            val cal = Calendar.getInstance().apply { timeInMillis = selectedUnlockAtMillis }
            DatePickerDialog(
                requireContext(),
                { _, year, month, dayOfMonth ->
                    val chosen = Calendar.getInstance().apply {
                        set(year, month, dayOfMonth, 9, 0, 0)
                    }
                    selectedUnlockAtMillis = chosen.timeInMillis
                    binding.etUnlockDate.setText(DateTimeUtils.formatDateOnly(selectedUnlockAtMillis))
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).apply {
                datePicker.minDate = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(1)
            }.show()
        }

        binding.btnAttachMedia.setOnClickListener {
            pickAttachmentsLauncher.launch(arrayOf("image/*", "application/pdf", "video/*", "audio/*", "text/plain"))
        }

        binding.btnSealCapsule.setOnClickListener {
            val title = binding.etTitle.text.toString().trim()
            val message = binding.etMessage.text.toString().trim()
            val recipient = binding.etRecipient.text.toString().trim()

            if (title.isEmpty()) {
                binding.tilTitle.error = getString(R.string.val_field_required)
                return@setOnClickListener
            }
            binding.tilTitle.error = null

            if (message.isEmpty()) {
                binding.tilMessage.error = getString(R.string.val_field_required)
                return@setOnClickListener
            }
            binding.tilMessage.error = null

            val type = when (binding.radioGroupCapsuleType.checkedRadioButtonId) {
                R.id.rbTypeFriend -> TimeCapsuleType.Friend
                R.id.rbTypeCommunity -> TimeCapsuleType.Community
                else -> TimeCapsuleType.Personal
            }

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Niêm phong Hộp thời gian?")
                .setMessage(getString(R.string.capsule_seal_warning))
                .setPositiveButton("Niêm phong ngay") { _, _ ->
                    val parts = buildAttachmentParts()
                    viewModel.createAndSealCapsule(
                        title = title,
                        message = message,
                        recipient = recipient,
                        type = type,
                        isPublic = binding.switchPrivacy.isChecked,
                        unlockAt = selectedUnlockAtMillis,
                        attachmentParts = parts
                    ) { success, msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        if (success) {
                            findNavController().navigate(R.id.capsuleVaultFragment)
                        }
                    }
                }
                .setNegativeButton(R.string.btn_cancel, null)
                .show()
        }
    }

    private fun buildAttachmentParts(): List<MultipartBody.Part> {
        val resolver = requireContext().contentResolver
        return selectedAttachmentUris.mapIndexedNotNull { index, uri ->
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val fileName = resolveFileName(uri, index)
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@mapIndexedNotNull null
            if (bytes.isEmpty()) return@mapIndexedNotNull null
            MultipartBody.Part.createFormData("files", fileName, bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
        }
    }

    private fun resolveFileName(uri: Uri, index: Int): String {
        requireContext().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return "attachment_${index + 1}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
