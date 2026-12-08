package ib.mi.remedi

import android.content.Intent
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.util.Log
import android.util.Patterns
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_REGISTERED_EMAIL = "registered_email"
    }

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var showPasswordCheck: CheckBox
    private lateinit var loginButton: Button
    private lateinit var createAccountLink: TextView
    private lateinit var backButton: ImageButton

    private lateinit var auth: FirebaseAuth

    private val registrationLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val email = result.data?.getStringExtra(EXTRA_REGISTERED_EMAIL).orEmpty()
            showCreatedAccount(email)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        if (auth.currentUser != null) {
            goToMainActivity()
            return
        }

        setContentView(R.layout.activity_login)

        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)
        showPasswordCheck = findViewById(R.id.showPasswordCheck)
        loginButton = findViewById(R.id.loginButton)
        createAccountLink = findViewById(R.id.createAccountLink)
        backButton = findViewById(R.id.backButton)

        backButton.setOnClickListener { finish() }

        showPasswordCheck.setOnCheckedChangeListener { _, isChecked ->
            val method = if (isChecked) null else PasswordTransformationMethod.getInstance()
            passwordInput.transformationMethod = method
            passwordInput.setSelection(passwordInput.text.length)
        }

        loginButton.setOnClickListener { logInRegisteredUser() }

        createAccountLink.setOnClickListener {
            registrationLauncher.launch(Intent(this, RegisterActivity::class.java))
        }

        intent.getStringExtra(EXTRA_REGISTERED_EMAIL)?.let { showCreatedAccount(it) }
    }

    private fun showCreatedAccount(email: String) {
        emailInput.setText(email)
        passwordInput.text.clear()
        Toast.makeText(this, R.string.account_created, Toast.LENGTH_LONG).show()
    }

    private fun validateLoginDetails(): Boolean {
        emailInput.error = null
        passwordInput.error = null

        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()

        return when {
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
            password.isEmpty() -> {
                passwordInput.error = getString(R.string.error_password_empty)
                passwordInput.requestFocus()
                false
            }
            else -> true
        }
    }

    private fun logInRegisteredUser() {
        if (!validateLoginDetails()) return

        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()

        loginButton.isEnabled = false

        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this) { task ->
                loginButton.isEnabled = true
                if (task.isSuccessful) {
                    goToMainActivity()
                } else {
                    Log.e("LoginActivity", "Sign-in failed", task.exception)
                    if (task.exception is FirebaseNetworkException) {
                        Toast.makeText(this, R.string.error_network, Toast.LENGTH_LONG).show()
                    } else {
                        passwordInput.error = getString(R.string.error_login_failed)
                        passwordInput.requestFocus()
                    }
                }
            }
    }

    private fun goToMainActivity() {
        val user = auth.currentUser
        val next = Intent(this, MainActivity::class.java).apply {
            putExtra("uID", user?.uid.orEmpty())
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(next)
        finish()
    }
}