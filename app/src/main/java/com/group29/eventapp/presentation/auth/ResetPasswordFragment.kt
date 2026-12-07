package com.group29.eventapp.presentation.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.group29.eventapp.R
import com.group29.eventapp.databinding.FragmentResetPasswordBinding
import com.group29.eventapp.di.ServiceLocator
import kotlinx.coroutines.launch

class ResetPasswordFragment : Fragment() {

    private var _binding: FragmentResetPasswordBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentResetPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefilledToken = arguments?.getString("token").orEmpty()
        if (prefilledToken.isNotBlank()) {
            binding.etResetToken.setText(prefilledToken)
        }

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigate(R.id.loginFragment)
            }
        }

        binding.btnConfirmReset.setOnClickListener {
            val token = binding.etResetToken.text?.toString()?.trim().orEmpty()
            val newPassword = binding.etNewPassword.text?.toString().orEmpty()
            val confirmPassword = binding.etConfirmPassword.text?.toString().orEmpty()

            if (!validateInputs(token, newPassword, confirmPassword)) {
                return@setOnClickListener
            }

            binding.btnConfirmReset.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                val result = ServiceLocator.authRemoteRepository.resetPassword(token, newPassword)
                binding.btnConfirmReset.isEnabled = true
                result.onSuccess { msg ->
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    val options = NavOptions.Builder()
                        .setPopUpTo(R.id.nav_graph, inclusive = true)
                        .build()
                    findNavController().navigate(R.id.loginFragment, null, options)
                }.onFailure { err ->
                    Snackbar.make(binding.root, err.message ?: "Đặt lại mật khẩu thất bại", Snackbar.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun validateInputs(token: String, newPassword: String, confirmPassword: String): Boolean {
        var valid = true
        if (token.isBlank()) {
            binding.tilResetToken.error = "Vui lòng nhập mã đặt lại mật khẩu"
            valid = false
        } else {
            binding.tilResetToken.error = null
        }

        val hasLetter = newPassword.any { it.isLetter() }
        val hasDigit = newPassword.any { it.isDigit() }
        if (newPassword.length !in 8..128 || !hasLetter || !hasDigit) {
            binding.tilNewPassword.error = "Mật khẩu phải từ 8 đến 128 ký tự, gồm cả chữ cái và chữ số"
            valid = false
        } else {
            binding.tilNewPassword.error = null
        }

        if (confirmPassword != newPassword) {
            binding.tilConfirmPassword.error = "Mật khẩu xác nhận không khớp"
            valid = false
        } else {
            binding.tilConfirmPassword.error = null
        }
        return valid
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
