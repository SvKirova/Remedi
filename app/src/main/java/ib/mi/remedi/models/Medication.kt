package ib.mi.remedi.models

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MedicationType(val units: List<String>) {
    TABLET(listOf("pill", "mg")),
    CAPSULE(listOf("capsule", "mg")),
    LIQUID(listOf("ml", "teaspoon", "tablespoon")),
    DROPS(listOf("drop", "ml")),
    INJECTION(listOf("ampoule", "syringe", "ml"))
}

enum class FoodRelation(val label: String) {
    BEFORE_MEALS("Before meals"),
    AFTER_MEALS("After meals"),
    WITH_FOOD("With food"),
    NONE("No food rule")
}

data class Medication(
    val id: String = "",
    val name: String = "",
    val type: MedicationType = MedicationType.TABLET,
    val dose: Double = 1.0,
    val unit: String = type.units[0],
    val foodRelation: FoodRelation = FoodRelation.NONE,
    val startDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
    val endDate: String? = null,
    val times: List<String> = emptyList(),
    val daysOfWeek: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val active: Boolean = true
) {
    companion object {
        fun fromMap(values: Map<String, Any>): Medication? {
            val id = values["id"] as? String ?: return null
            val name = values["name"] as? String ?: return null

            val typeString = values["type"] as? String
            val medType = if (typeString != null) {
                try {
                    MedicationType.valueOf(typeString)
                } catch (_: Exception) {
                    MedicationType.TABLET
                }
            } else {
                MedicationType.TABLET
            }

            val foodString = values["foodRelation"] as? String
            val food = if (foodString != null) {
                try {
                    FoodRelation.valueOf(foodString)
                } catch (_: Exception) {
                    FoodRelation.NONE
                }
            } else {
                FoodRelation.NONE
            }

            val dose = (values["dose"] as? Number)?.toDouble() ?: 1.0
            val unit = values["unit"] as? String ?: medType.units[0]
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val startDate = values["startDate"] as? String ?: today
            val endDate = values["endDate"] as? String

            val timesList = mutableListOf<String>()
            val rawTimes = values["times"] as? List<*>
            if (rawTimes != null) {
                for (item in rawTimes) {
                    if (item is String) {
                        timesList.add(item)
                    }
                }
            }

            val daysList = mutableListOf<Int>()
            val rawDays = values["daysOfWeek"] as? List<*>
            if (rawDays != null) {
                for (item in rawDays) {
                    if (item is Number) {
                        daysList.add(item.toInt())
                    }
                }
            }
            if (daysList.isEmpty()) {
                daysList.addAll(listOf(1, 2, 3, 4, 5, 6, 7))
            }

            val active = values["active"] as? Boolean ?: true

            return Medication(
                id,
                name,
                medType,
                dose,
                unit,
                food,
                startDate,
                endDate,
                timesList,
                daysList,
                active
            )
        }
    }
}