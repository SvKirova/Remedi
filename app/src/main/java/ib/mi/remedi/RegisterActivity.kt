package ib.mi.remedi

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.method.PasswordTransformationMethod
import android.util.Log
import android.util.Patterns
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import ib.mi.remedi.models.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var fullNameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var confirmPasswordInput: EditText
    private lateinit var showPasswordsCheck: CheckBox
    private lateinit var passwordRequirements: TextView
    private lateinit var registerButton: Button
    private lateinit var signInLink: TextView
    private lateinit var backButton: ImageButton

    private lateinit var auth: FirebaseAuth
    private val firestore = FirestoreClass()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        auth = FirebaseAuth.getInstance()

        fullNameInput = findViewById(R.id.fullNameInput)
        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput)
        showPasswordsCheck = findViewById(R.id.showPasswordsCheck)
        passwordRequirements = findViewById(R.id.passwordRequirements)
        registerButton = findViewById(R.id.registerButton)
        signInLink = findViewById(R.id.signInLink)
        backButton = findViewById(R.id.backButton)

        backButton.setOnClickListener { finish() }
        signInLink.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
            finish()
        }

        showPasswordsCheck.setOnCheckedChangeListener { _, isChecked ->
            val method = if (isChecked) null else PasswordTransformationMethod.getInstance()
            passwordInput.transformationMethod = method
            confirmPasswordInput.transformationMethod = method
            passwordInput.setSelection(passwordInput.text.length)
            confirmPasswordInput.setSelection(confirmPasswordInput.text.length)
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateRequirements()
            }

            override fun afterTextChanged(s: Editable?) {}
        }
        passwordInput.addTextChangedListener(watcher)
        confirmPasswordInput.addTextChangedListener(watcher)
        updateRequirements()

        registerButton.setOnClickListener { registerUser() }
    }

    private fun updateRequirements() {
        val password = passwordInput.text.toString()
        val confirm = confirmPasswordInput.text.toString()
        val digits = PasswordRules.countDigits(password)
        val special = PasswordRules.countSpecial(password)
        val match = confirm.isNotEmpty() && confirm == password

        fun tick(ok: Boolean) = if (ok) "✓" else "✗"

        passwordRequirements.text = getString(
            R.string.requirements_live,
            tick(PasswordRules.hasMinLength(password)),
            password.length,
            tick(PasswordRules.hasEnoughDigits(password)),
            digits,
            tick(PasswordRules.hasEnoughSpecial(password)),
            special,
            tick(match)
        )
    }

    private fun validateRegisterDetails(): Boolean {
        fullNameInput.error = null
        emailInput.error = null
        passwordInput.error = null
        confirmPasswordInput.error = null

        val name = fullNameInput.text.toString().trim()
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        val confirm = confirmPasswordInput.text.toString()

        return when {
            name.isEmpty() -> {
                fullNameInput.error = getString(R.string.error_name_empty)
                fullNameInput.requestFocus()
                false
            }

            name.length > PasswordRules.MAX_NAME_LENGTH -> {
                fullNameInput.error = "Name must be 80 characters or fewer"
                fullNameInput.requestFocus()
                false
            }

            email.isEmpty() -> {
                emailInput.error = getString(R.string.error_email_empty)
                emailInput.requestFocus()
                false
            }

            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                emailInput.error = getString(R.string.error_email_invalid)
                emailInput.requestFocus()
                false
            }

            !PasswordRules.hasMinLength(password) -> {
                passwordInput.error = getString(R.string.error_password_short)
                passwordInput.requestFocus()
                false
            }

            !PasswordRules.hasEnoughDigits(password) -> {
                passwordInput.error = getString(R.string.error_password_digit)
                passwordInput.requestFocus()
                false
            }

            !PasswordRules.hasEnoughSpecial(password) -> {
                passwordInput.error = getString(R.string.error_password_special)
                passwordInput.requestFocus()
                false
            }

            confirm.isEmpty() -> {
                confirmPasswordInput.error = getString(R.string.error_confirm_empty)
                confirmPasswordInput.requestFocus()
                false
            }

            confirm != password -> {
                confirmPasswordInput.error = getString(R.string.error_confirm_mismatch)
                confirmPasswordInput.requestFocus()
                false
            }

            else -> true
        }
    }

    private fun registerUser() {
        if (!validateRegisterDetails()) {
            return
        }

        val name = fullNameInput.text.toString().trim()
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()

        registerButton.isEnabled = false

        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(this) { task ->
            if (task.isSuccessful) {
                val uid = task.result?.user?.uid
                if (uid == null) {
                    registerButton.isEnabled = true
                    auth.signOut()
                    return@addOnCompleteListener
                }

                val user = User(uid, name, email)

                lifecycleScope.launch {
                    try {
                        firestore.registerUser(user)
                        auth.signOut()

                        val reply = Intent().apply {
                            putExtra(LoginActivity.EXTRA_REGISTERED_EMAIL, email)
                        }
                        setResult(RESULT_OK, reply)
                        finish()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("RegisterActivity", "Save user failed", e)
                        auth.signOut()
                        Toast.makeText(
                            this@RegisterActivity,
                            "Save failed. Please try again.",
                            Toast.LENGTH_LONG
                        ).show()
                    } finally {
                        registerButton.isEnabled = true
                    }
                }
            } else {
                registerButton.isEnabled = true
                Log.e("RegisterActivity", "Registration failed", task.exception)
                Toast.makeText(
                    this,
                    "Registration failed. Check your input and connection.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}