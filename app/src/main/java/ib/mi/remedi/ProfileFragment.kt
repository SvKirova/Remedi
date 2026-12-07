package ib.mi.remedi

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import ib.mi.remedi.models.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirestoreClass()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val firebaseUser = auth.currentUser
        if (firebaseUser == null) {
            openLoginAndClearHistory()
            return
        }

        val nameText = view.findViewById<TextView>(R.id.profileName)
        val emailText = view.findViewById<TextView>(R.id.profileEmail)

        emailText.text = firebaseUser.email
        nameText.text = firebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: getString(R.string.profile_no_name)

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val data = firestore.loadUserData(firebaseUser.uid)
                if (data != null) {
                    val user = User.fromMap(data)
                    if (!user.name.isNullOrBlank()) {
                        nameText.text = user.name
                    }
                    if (user.email.isNotBlank()) {
                        emailText.text = user.email
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ProfileFragment", "Load profile failed", e)
                context?.let { ctx ->
                    Toast.makeText(ctx, R.string.error_generic, Toast.LENGTH_SHORT).show()
                }
            }
        }

        view.findViewById<Button>(R.id.logoutButton).setOnClickListener {
            showSignOutConfirmation()
        }
    }

    private fun showSignOutConfirmation() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.sign_out_title)
            .setPositiveButton(R.string.sign_out) { _, _ ->
                auth.signOut()
                openLoginAndClearHistory()
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }

    private fun openLoginAndClearHistory() {
        val intent = Intent(requireContext(), LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        requireActivity().finish()
    }
}