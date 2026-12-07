package com.example.cityguide.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.cityguide.R
import com.example.cityguide.data.DataRepository
import com.example.cityguide.databinding.ActivityAuthBinding
import com.example.cityguide.ui.main.MainActivity

/**
 * Login / Registration screen (AuthScreen).
 *
 * Users register and log in with a username + password. After a successful
 * login the session is persisted, allowing the user to share their location,
 * add venues and submit reviews across restarts.
 */
class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding

    /** true = login mode, false = sign-up mode. */
    private var isLoginMode = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Already logged in? Skip the auth screen entirely (auto-login).
        if (DataRepository.currentUser != null) {
            goToMain()
            return
        }

        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // The MaterialButtonToggleGroup switches between Log In / Sign Up.
        binding.toggleMode.addOnButtonCheckedListener { _, _, isChecked ->
            if (isChecked) updateMode()
        }

        binding.btnSubmit.setOnClickListener { submit() }
    }

    /** Shows/hides the confirm-password field according to the selected mode. */
    private fun updateMode() {
        isLoginMode = binding.btnModeLogin.isChecked
        binding.tilConfirmPassword.visibility =
            if (isLoginMode) View.GONE else View.VISIBLE
        binding.txtAuthHint.setText(
            if (isLoginMode) R.string.login_hint_text
            else R.string.auth_subtitle
        )
        binding.btnSubmit.text =
            getString(if (isLoginMode) R.string.login else R.string.signup)
        clearErrors()
    }

    /** Validates the input and performs login or registration. */
    private fun submit() {
        clearErrors()
        val username = binding.etUsername.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        var valid = true

        if (username.length < 3) {
            binding.tilUsername.error = getString(R.string.error_username_short)
            valid = false
        }
        if (password.length < 4) {
            binding.tilPassword.error = getString(R.string.error_password_short)
            valid = false
        }
        if (!isLoginMode) {
            val confirm = binding.etConfirmPassword.text?.toString().orEmpty()
            if (password != confirm) {
                binding.tilConfirmPassword.error = getString(R.string.error_password_mismatch)
                valid = false
            }
        }
        if (!valid) return

        binding.progressAuth.visibility = View.VISIBLE
        binding.btnSubmit.isEnabled = false

        val success = if (isLoginMode) {
            DataRepository.login(username, password)
        } else {
            val registered = DataRepository.register(username, password)
            if (!registered) {
                binding.tilUsername.error = getString(R.string.error_username_taken)
            }
            registered
        }

        binding.progressAuth.visibility = View.GONE
        binding.btnSubmit.isEnabled = true

        if (success) {
            goToMain()
        } else if (isLoginMode) {
            Toast.makeText(this, R.string.error_wrong_credentials, Toast.LENGTH_SHORT).show()
        }
    }

    private fun clearErrors() {
        binding.tilUsername.error = null
        binding.tilPassword.error = null
        binding.tilConfirmPassword.error = null
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
