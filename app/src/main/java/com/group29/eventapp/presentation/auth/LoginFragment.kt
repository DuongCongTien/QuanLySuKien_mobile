package com.group29.eventapp.presentation.auth

import android.app.AlertDialog
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.group29.eventapp.BuildConfig
import com.group29.eventapp.R
import com.group29.eventapp.common.MotionHelper
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.remote.ApiEndpointManager
import com.group29.eventapp.databinding.DialogForgotPasswordBinding
import com.group29.eventapp.databinding.FragmentLoginBinding
import com.group29.eventapp.di.ServiceLocator
import kotlinx.coroutines.launch

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (SessionManager.isLoggedIn.value) {
            val destAction = if (SessionManager.isOrganizer()) {
                R.id.action_login_to_org_dashboard
            } else {
                R.id.action_login_to_home
            }
            findNavController().navigate(destAction)
            return
        }

        MotionHelper.applyPressFeedback(binding.btnLogin)
        MotionHelper.fadeInStaggered(listOf(binding.tilEmail, binding.tilPassword, binding.btnLogin), baseDelay = 40L)

        // Tự điền email vừa đăng ký thành công nếu chuyển từ màn Đăng ký về
        findNavController().currentBackStackEntry?.savedStateHandle
            ?.getLiveData<String>("prefill_email")
            ?.observe(viewLifecycleOwner) { registeredEmail ->
                if (!registeredEmail.isNullOrBlank()) {
                    binding.etEmail.setText(registeredEmail)
                    binding.etPassword.setText("")
                    binding.etPassword.requestFocus()
                    findNavController().currentBackStackEntry?.savedStateHandle?.remove<String>("prefill_email")
                }
            }

        // Đăng nhập thường với form validate
        binding.btnLogin.setOnClickListener {
            if (validateLoginForm()) {
                val email = binding.etEmail.text?.toString()?.trim().orEmpty()
                val password = binding.etPassword.text?.toString().orEmpty()
                binding.btnLogin.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = ServiceLocator.authRemoteRepository.login(email, password)
                    if (_binding == null || !isAdded) return@launch
                    binding.btnLogin.isEnabled = true
                    result.onSuccess { auth ->
                        MotionHelper.performConfirmHaptic(binding.btnLogin)
                        Toast.makeText(requireContext(), "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
                        if (auth.user.role.equals("ORGANIZER", ignoreCase = true)) {
                            findNavController().navigate(R.id.action_login_to_org_dashboard)
                        } else {
                            findNavController().navigate(R.id.action_login_to_home)
                        }
                    }.onFailure { err ->
                        MotionHelper.shakeError(binding.btnLogin)
                        Snackbar.make(binding.root, err.message ?: "Đăng nhập thất bại", Snackbar.LENGTH_LONG).show()
                    }
                }
            } else {
                MotionHelper.shakeError(binding.btnLogin)
            }
        }

        // Quên mật khẩu
        binding.tvForgotPassword.setOnClickListener {
            showForgotPasswordDialog()
        }

        // Điều hướng sang Đăng ký
        binding.tvGoToRegister.setOnClickListener {
            findNavController().navigate(R.id.action_login_to_register)
        }

        // Nhấn giữ logo (chỉ ở bản Debug) để xem hoặc đổi địa chỉ máy chủ Backend khi đổi mạng Wi-Fi
        if (BuildConfig.DEBUG) {
            (binding.ivLogo.parent as? View)?.setOnLongClickListener {
                showServerEndpointDialog()
                true
            }
        }
    }

    private fun showServerEndpointDialog() {
        val input = EditText(requireContext()).apply {
            hint = "http://192.168.1.x:8080/"
            setText(ApiEndpointManager.getCustomBaseUrl() ?: ApiEndpointManager.currentBaseUrl)
            setPadding(48, 32, 48, 32)
        }
        val mode = if (ApiEndpointManager.isRunningOnEmulator()) "Giả lập Android" else "Điện thoại thật"
        AlertDialog.Builder(requireContext())
            .setTitle("Cấu hình máy chủ ($mode)")
            .setMessage("Đang dùng: ${ApiEndpointManager.currentBaseUrl}\nĐể trống hoặc bấm Tự động để app tự dò 10.0.2.2 / USB 127.0.0.1 / Wi-Fi LAN.")
            .setView(input)
            .setPositiveButton("Lưu") { _, _ ->
                val raw = input.text?.toString()?.trim().orEmpty()
                if (ApiEndpointManager.setCustomBaseUrl(requireContext(), raw.ifEmpty { null })) {
                    Toast.makeText(requireContext(), "Đã chuyển sang: ${ApiEndpointManager.currentBaseUrl}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(requireContext(), "Địa chỉ URL không hợp lệ", Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton("Tự động") { _, _ ->
                ApiEndpointManager.setCustomBaseUrl(requireContext(), null)
                Toast.makeText(requireContext(), "Đã bật chế độ tự động: ${ApiEndpointManager.currentBaseUrl}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun validateLoginForm(): Boolean {
        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        var isValid = true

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

        return isValid
    }

    private fun showForgotPasswordDialog() {
        val dialogBinding = DialogForgotPasswordBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .setNeutralButton("Đã có mã đổi MK?") { _, _ ->
                findNavController().navigate(R.id.resetPasswordFragment)
            }
            .create()

        dialogBinding.btnCancelForgot.setOnClickListener {
            dialog.dismiss()
        }

        dialogBinding.btnSubmitForgot.setOnClickListener {
            val email = dialogBinding.etForgotEmail.text?.toString()?.trim().orEmpty()
            if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                dialogBinding.tilForgotEmail.error = getString(R.string.val_email_invalid)
            } else {
                dialogBinding.btnSubmitForgot.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = ServiceLocator.authRemoteRepository.forgotPassword(email)
                    dialogBinding.btnSubmitForgot.isEnabled = true
                    result.onSuccess { msg ->
                        dialog.dismiss()
                        Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG)
                            .setAction("Nhập mã đổi MK") {
                                findNavController().navigate(R.id.resetPasswordFragment)
                            }
                            .show()
                    }.onFailure { err ->
                        dialogBinding.tilForgotEmail.error = err.message ?: "Không thể gửi yêu cầu"
                    }
                }
            }
        }

        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
