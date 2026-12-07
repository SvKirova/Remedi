package ib.mi.remedi.models

/**
 * Data class representing a user in the Firestore database.
 *
 * This class is used to map user data to/from Firestore documents. It includes fields for common
 * user attributes like name and email
 *
 * @param id The unique ID of the user, typically corresponding to the Firebase Authentication user ID.
 * @param name The user's full name.
 * @param email The user's email address.
 */
data class User(
    val id: String = "",
    val name: String? = null,
    val email: String = ""
) {
    companion object {
        fun fromMap(data: Map<String, Any?>): User {
            return User(
                id = data["id"] as? String ?: "",
                name = data["name"] as? String,
                email = data["email"] as? String ?: ""
            )
        }
    }
}