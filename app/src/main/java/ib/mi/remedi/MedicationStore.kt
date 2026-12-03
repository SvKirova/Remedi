package ib.mi.remedi

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

object DateUtils {
    private const val DATE_PATTERN = "yyyy-MM-dd"
    private const val DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm"
    private const val TIME_PATTERN = "HH:mm"

    private fun fmt(pattern: String) = SimpleDateFormat(pattern, Locale.US)

    fun today(): String = fmt(DATE_PATTERN).format(Calendar.getInstance().time)

    fun plusDays(date: String, days: Int): String {
        val cal = Calendar.getInstance()
        cal.time = fmt(DATE_PATTERN).parse(date)!!
        cal.add(Calendar.DAY_OF_YEAR, days)
        return fmt(DATE_PATTERN).format(cal.time)
    }

    fun dayOfWeek(date: String): Int {
        val cal = Calendar.getInstance()
        cal.time = fmt(DATE_PATTERN).parse(date)!!
        return (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1
    }

    fun toMillis(date: String, time: String): Long =
        fmt(DATE_TIME_PATTERN).parse("$date $time")!!.time

    fun timeOf(millis: Long): String = fmt(TIME_PATTERN).format(millis)
}

enum class MedicationType(val label: String, val units: List<String>) {
    TABLET("Tablets", listOf("pill", "mg")),
    CAPSULE("Capsule", listOf("capsule", "mg")),
    LIQUID("Liquid", listOf("ml", "teaspoon", "tablespoon")),
    DROPS("Drops", listOf("drop", "ml")),
    INJECTION("Injection", listOf("ampoule", "syringe", "ml"))
}

enum class FoodRelation { BEFORE_MEALS, AFTER_MEALS, WITH_FOOD, NONE }

enum class DoseStatus { PENDING, TAKEN, SKIPPED }

data class Medication(
    val id: String = "",
    val name: String = "",
    val type: MedicationType = MedicationType.TABLET,
    val dose: Double = 1.0,
    val unit: String = type.units.first(),
    val foodRelation: FoodRelation = FoodRelation.NONE,
    val startDate: String = DateUtils.today(),
    val endDate: String? = null,
    val times: List<String> = emptyList(),
    val daysOfWeek: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val active: Boolean = true
)

data class IntakeLog(
    val id: String = "",
    val medicationId: String = "",
    val scheduledAt: Long = System.currentTimeMillis(),
    val takenAt: Long? = null,
    val status: DoseStatus = DoseStatus.TAKEN,
    val note: String? = null
)

data class DoseItem(val medication: Medication, val scheduledAt: Long, val log: IntakeLog?) {
    val name: String get() = medication.name
    val time: String get() = DateUtils.timeOf(scheduledAt)
    val status: DoseStatus get() = log?.status ?: DoseStatus.PENDING
    val note: String? get() = log?.note

    val amount: String
        get() {
            val d = if (medication.dose % 1.0 == 0.0) medication.dose.toInt().toString()
            else medication.dose.toString()
            return "$d ${medication.unit}"
        }
}

object MedicationStore {
    private val medications = mutableListOf<Medication>()
    private val logs = mutableListOf<IntakeLog>()

    init {
        seedSampleData()
    }

    fun addMedication(med: Medication): Medication {
        require(med.unit in med.type.units) { "${med.unit} is not valid for ${med.type.label}" }
        val saved = med.copy(id = UUID.randomUUID().toString())
        medications.add(saved)
        return saved
    }

    private fun Medication.isScheduledOn(date: String): Boolean =
        active &&
                date >= startDate &&
                (endDate == null || date <= endDate) &&
                DateUtils.dayOfWeek(date) in daysOfWeek

    private fun findLog(medicationId: String, scheduledAt: Long): IntakeLog? =
        logs.firstOrNull { it.medicationId == medicationId && it.scheduledAt == scheduledAt }

    fun dosesFor(date: String): List<DoseItem> =
        medications
            .filter { it.isScheduledOn(date) }
            .flatMap { med ->
                med.times.map { time ->
                    val scheduledAt = DateUtils.toMillis(date, time)
                    DoseItem(med, scheduledAt, findLog(med.id, scheduledAt))
                }
            }
            .sortedBy { it.scheduledAt }

    fun setStatus(dose: DoseItem, status: DoseStatus) {
        val existing = findLog(dose.medication.id, dose.scheduledAt)

        if (status == DoseStatus.PENDING) {
            existing?.let { logs.remove(it) }
            return
        }

        val takenAt = if (status == DoseStatus.TAKEN) System.currentTimeMillis() else null
        if (existing == null) {
            logs.add(
                IntakeLog(
                    id = UUID.randomUUID().toString(),
                    medicationId = dose.medication.id,
                    scheduledAt = dose.scheduledAt,
                    takenAt = takenAt,
                    status = status
                )
            )
        } else {
            logs[logs.indexOf(existing)] = existing.copy(status = status, takenAt = takenAt)
        }
    }

    fun setNote(dose: DoseItem, note: String?) {
        val existing = findLog(dose.medication.id, dose.scheduledAt) ?: return
        logs[logs.indexOf(existing)] = existing.copy(note = note?.takeIf { it.isNotBlank() })
    }

    private fun seedSampleData() {
        val today = DateUtils.today()
        val start = DateUtils.plusDays(today, -7)

        addMedication(Medication(
            name = "Ibuprofen", type = MedicationType.TABLET, dose = 400.0, unit = "mg",
            foodRelation = FoodRelation.AFTER_MEALS,
            startDate = start, times = listOf("08:15")
        ))

        addMedication(Medication(
            name = "Iron", type = MedicationType.CAPSULE, dose = 20.0, unit = "mg",
            foodRelation = FoodRelation.BEFORE_MEALS,
            startDate = start, times = listOf("13:00")
        ))

        addMedication(Medication(
            name = "Cough syrup", type = MedicationType.LIQUID, dose = 2.0, unit = "teaspoon",
            foodRelation = FoodRelation.WITH_FOOD,
            startDate = start, times = listOf("09:00", "21:00")
        ))

        addMedication(Medication(
            name = "Eye drops", type = MedicationType.DROPS, dose = 2.0, unit = "drop",
            foodRelation = FoodRelation.NONE,
            startDate = start, times = listOf("12:00")
        ))

        addMedication(Medication(
            name = "Vitamin B12", type = MedicationType.INJECTION, dose = 1.0, unit = "ampoule",
            foodRelation = FoodRelation.NONE,
            startDate = start, times = listOf("09:30")
        ))

        val doses = dosesFor(today)
        doses.firstOrNull { it.name == "Ibuprofen" }
            ?.let { setStatus(it, DoseStatus.TAKEN) }
        doses.firstOrNull { it.name == "Cough syrup" && it.time == "09:00" }
            ?.let { setStatus(it, DoseStatus.SKIPPED) }
    }
}