package ib.mi.remedi

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import ib.mi.remedi.models.Medication
import ib.mi.remedi.models.User
import ib.mi.remedi.models.IntakeLog

/**
 * A class that handles Firestore operations using Kotlin coroutines.
 */
class FirestoreClass {

    private val mFireStore = FirebaseFirestore.getInstance()

    /**
     * Registers or updates a user in Firestore.
     *
     * @param user The user object to save.
     * @throws Exception If there is an error during the save operation.
     */
    suspend fun registerOrUpdateUser(user: User) {
        try {
            mFireStore.collection("users").document(user.id).set(user).await()
        } catch (e: Exception) {
            throw Exception("Error saving user data: ${e.message}")
        }
    }

    /**
     * Loads user data from Firestore.
     *
     * @param userId The ID of the user whose data is to be loaded.
     * @return A map containing user data, or null if the document does not exist.
     * @throws Exception If there is an error during the fetch operation.
     */
    suspend fun loadUserData(userId: String): Map<String, Any>? {
        try {
            val documentSnapshot = mFireStore.collection("users")
                .document(userId)
                .get()
                .await()
            return documentSnapshot.data
        } catch (e: Exception) {
            throw Exception("Error loading user data: ${e.message}")
        }
    }

    /**
     * Saves or merges a medication schedule in the user's medications subcollection.
     *
     * @param userId The ID of the user who owns the medication.
     * @param medication The medication object to save.
     * @throws Exception If there is an error during the save operation.
     */
    suspend fun saveMedication(userId: String, medication: Medication) {
        try {
            mFireStore.collection("users")
                .document(userId)
                .collection("medications")
                .document(medication.id)
                .set(medication, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            throw Exception("Error saving medication: ${e.message}")
        }
    }

    /**
     * Loads all medication schedules for a user from Firestore.
     *
     * @param userId The ID of the user whose medications are to be loaded.
     * @return A list of valid Medication objects stored under the user's document.
     * @throws Exception If there is an error during the fetch operation.
     */
    suspend fun loadMedications(userId: String): List<Medication> {
        try {
            val snapshot = mFireStore.collection("users")
                .document(userId)
                .collection("medications")
                .get()
                .await()

            return snapshot.documents.mapNotNull { doc ->
                doc.data?.let { Medication.fromMap(it) }
            }
        } catch (e: Exception) {
            throw Exception("Error loading medications: ${e.message}")
        }
    }

    /**
     * Deletes a medication schedule from the user's medications subcollection.
     *
     * @param userId The ID of the user who owns the medication.
     * @param medicationId The ID of the medication document to delete.
     * @throws Exception If there is an error during the delete operation.
     */
    suspend fun deleteMedication(userId: String, medicationId: String) {
        try {
            mFireStore.collection("users")
                .document(userId)
                .collection("medications")
                .document(medicationId)
                .delete()
                .await()
        } catch (e: Exception) {
            throw Exception("Error deleting medication: ${e.message}")
        }
    }

    /**
     * Saves or merges a daily intake log in the user's intakeLogs subcollection.
     *
     * @param userId The ID of the user who owns the intake log.
     * @param log The intake log object to save.
     * @throws Exception If there is an error during the save operation.
     */
    suspend fun saveIntakeLog(userId: String, log: IntakeLog) {
        try {
            mFireStore.collection("users")
                .document(userId)
                .collection("intakeLogs")
                .document(log.id)
                .set(log, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            throw Exception("Error saving intake log: ${e.message}")
        }
    }

    /**
     * Loads all daily intake logs for a user from Firestore.
     *
     * @param userId The ID of the user whose intake logs are to be loaded.
     * @return A list of valid IntakeLog objects stored under the user's document.
     * @throws Exception If there is an error during the fetch operation.
     */
    suspend fun loadIntakeLogs(userId: String): List<IntakeLog> {
        try {
            val snapshot = mFireStore.collection("users")
                .document(userId)
                .collection("intakeLogs")
                .get()
                .await()

            return snapshot.documents.mapNotNull { doc ->
                doc.data?.let { IntakeLog.fromMap(it) }
            }
        } catch (e: Exception) {
            throw Exception("Error loading intake logs: ${e.message}")
        }
    }

    /**
     * Updates specific fields in a user's intake log document while preserving other fields.
     *
     * @param userId The ID of the user who owns the intake log.
     * @param logId The ID of the intake log document to update.
     * @param changes A map containing only the fields and new values to update.
     * @throws Exception If there is an error during the update operation.
     */
    suspend fun updateIntakeLogFields(
        userId: String,
        logId: String,
        changes: Map<String, Any>
    ) {
        try {
            mFireStore.collection("users")
                .document(userId)
                .collection("intakeLogs")
                .document(logId)
                .update(changes)
                .await()
        } catch (e: Exception) {
            throw Exception("Error updating intake log: ${e.message}")
        }
    }
}