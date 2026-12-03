package ib.mi.remedi

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private val auth = FirebaseAuth.getInstance()
    private val firestoreClass = FirestoreClass()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val firebaseUser = auth.currentUser
        if (firebaseUser == null) {
            openLoginAndClearHistory()
            return
        }

        val nameText = view.findViewById<TextView>(R.id.profileName)
        val emailText = view.findViewById<TextView>(R.id.profileEmail)
        val uidText = view.findViewById<TextView>(R.id.profileUid)

        emailText.text = firebaseUser.email
        nameText.text = getString(R.string.profile_no_name)

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val data = firestoreClass.loadUserData(firebaseUser.uid)
                if (data != null) {
                    val user = User.fromMap(data)
                    if (!user.name.isNullOrBlank()) {
                        nameText.text = user.name
                    }
                    if (user.email.isNotBlank()) {
                        emailText.text = user.email
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(
                    requireContext(),
                    e.message ?: "Could not load profile.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        view.findViewById<Button>(R.id.logoutButton).setOnClickListener {
            auth.signOut()
            openLoginAndClearHistory()
        }
    }

    private fun openLoginAndClearHistory() {
        val intent = Intent(requireContext(), LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }
}