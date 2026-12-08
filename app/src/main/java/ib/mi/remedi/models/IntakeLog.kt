package ib.mi.remedi.models

enum class DoseStatus { PENDING, TAKEN, SKIPPED }

data class IntakeLog(
    val id: String = "",
    val medicationId: String = "",
    val scheduledAt: Long = System.currentTimeMillis(),
    val takenAt: Long? = null,
    val status: DoseStatus = DoseStatus.PENDING,
    val note: String = ""
) {
    companion object {
        fun fromMap(values: Map<String, Any>): IntakeLog? {
            val id = values["id"] as? String ?: return null
            val medicationId = values["medicationId"] as? String ?: return null
            val scheduledAt = (values["scheduledAt"] as? Number)?.toLong() ?: return null
            val takenAt = (values["takenAt"] as? Number)?.toLong()

            val statusString = values["status"] as? String
            val doseStatus = if (statusString != null) {
                try {
                    DoseStatus.valueOf(statusString)
                } catch (_: Exception) {
                    DoseStatus.PENDING
                }
            } else {
                DoseStatus.PENDING
            }

            val note = values["note"] as? String ?: ""

            return IntakeLog(
                id,
                medicationId,
                scheduledAt,
                takenAt,
                doseStatus,
                note
            )
        }
    }
}