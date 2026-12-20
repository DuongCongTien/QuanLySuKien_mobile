package com.group29.eventapp.presentation.auth

import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.group29.eventapp.R
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.databinding.FragmentRegisterBinding
import com.group29.eventapp.di.ServiceLocator
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            if (!findNavController().popBackStack()) {
                findNavController().navigateUp()
            }
        }

        var selectedRole = "ATTENDEE"
        binding.toggleAccountRole.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            selectedRole = if (checkedId == R.id.btnRoleOrganizer) "ORGANIZER" else "ATTENDEE"
            binding.tvRoleDescription.text = if (selectedRole == "ORGANIZER") {
                getString(R.string.register_role_desc_organizer)
            } else {
                getString(R.string.register_role_desc_attendee)
            }
        }

        MotionHelper.applyPressFeedback(binding.btnRegister)
        binding.btnRegister.setOnClickListener {
            if (validateRegisterForm()) {
                val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
                val email = binding.etEmail.text?.toString()?.trim().orEmpty()
                val password = binding.etPassword.text?.toString().orEmpty()
                binding.btnRegister.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = ServiceLocator.authRemoteRepository.register(
                        fullName = fullName,
                        email = email,
                        password = password,
                        role = selectedRole
                    )
                    if (_binding == null || !isAdded) return@launch
                    binding.btnRegister.isEnabled = true
                    result.onSuccess {
                        MotionHelper.performConfirmHaptic(binding.btnRegister)
                        val roleLabel = if (selectedRole == "ORGANIZER") "Ban tổ chức" else "Người tham dự"
                        Toast.makeText(
                            requireContext(),
                            "Đăng ký tài khoản $roleLabel thành công! Vui lòng đăng nhập.",
                            Toast.LENGTH_LONG
                        ).show()
                        val navController = findNavController()
                        navController.previousBackStackEntry?.savedStateHandle?.set("prefill_email", email)
                        if (!navController.popBackStack(R.id.loginFragment, false)) {
                            navController.navigate(R.id.action_register_to_login)
                        }
                    }.onFailure { err ->
                        MotionHelper.shakeError(binding.btnRegister)
                        Toast.makeText(requireContext(), err.message ?: "Đăng ký thất bại", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                MotionHelper.shakeError(binding.btnRegister)
            }
        }

        binding.tvGoToLogin.setOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun validateRegisterForm(): Boolean {
        val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        val confirmPassword = binding.etConfirmPassword.text?.toString().orEmpty()
        var isValid = true

        if (fullName.isEmpty()) {
            binding.tilFullName.error = getString(R.string.val_field_required)
            isValid = false
        } else {
            binding.tilFullName.error = null
        }

        if (email.isEmpty()) {
            binding.tilEmail.error = getString(R.string.val_field_required)
            isValid = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = getString(R.string.val_email_invalid)
            isValid = false
        } else {
            binding.tilEmail.error = null
        }

        if (password.isEmpty()) {
            binding.tilPassword.error = getString(R.string.val_field_required)
            isValid = false
        } else if (password.length < 6) {
            binding.tilPassword.error = getString(R.string.val_password_short)
            isValid = false
        } else {
            binding.tilPassword.error = null
        }

        if (confirmPassword.isEmpty()) {
            binding.tilConfirmPassword.error = getString(R.string.val_field_required)
            isValid = false
        } else if (confirmPassword != password) {
            binding.tilConfirmPassword.error = getString(R.string.val_password_not_match)
            isValid = false
        } else {
            binding.tilConfirmPassword.error = null
        }

        return isValid
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
