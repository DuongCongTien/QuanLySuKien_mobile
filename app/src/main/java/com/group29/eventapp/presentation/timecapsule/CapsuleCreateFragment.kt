package com.group29.eventapp.presentation.timecapsule

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.group29.eventapp.R
import com.group29.eventapp.common.DateTimeUtils
import com.group29.eventapp.data.model.TimeCapsuleType
import com.group29.eventapp.databinding.FragmentCapsuleCreateBinding
import java.util.Calendar
import java.util.concurrent.TimeUnit

class CapsuleCreateFragment : Fragment() {

    private var _binding: FragmentCapsuleCreateBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CapsuleCreateViewModel by viewModels()
    private var selectedUnlockAtMillis: Long = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(3)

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
            Toast.makeText(requireContext(), "Tính năng đính kèm tệp đang sẵn sàng tích hợp.", Toast.LENGTH_SHORT).show()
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
                    viewModel.createAndSealCapsule(
                        title = title,
                        message = message,
                        recipient = recipient,
                        type = type,
                        isPublic = binding.switchPrivacy.isChecked,
                        unlockAt = selectedUnlockAtMillis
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
