package ib.mi.remedi

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.ToggleButton
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import ib.mi.remedi.models.FoodRelation
import ib.mi.remedi.models.Medication
import ib.mi.remedi.models.MedicationType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AddMedicationActivity : AppCompatActivity() {

    private val firestore = FirestoreClass()
    private lateinit var userId: String
    private var editingMedicationId: String? = null

    private lateinit var medNameInput: EditText
    private lateinit var medDoseInput: EditText
    private lateinit var unitValueText: TextView
    private lateinit var timesContainer: LinearLayout
    private lateinit var startDateText: TextView
    private lateinit var endDateText: TextView
    private lateinit var addButton: Button
    private lateinit var deleteMedButton: Button

    private var selectedType = MedicationType.TABLET
    private var selectedUnit = MedicationType.TABLET.units[0]
    private var selectedFood = FoodRelation.NONE
    private val doseTimes = mutableListOf("08:00")
    private var startDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private var endDate: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(this, "Please sign in first.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        userId = user.uid
        editingMedicationId = intent.getStringExtra("EDIT_MEDICATION_ID")

        enableEdgeToEdge()
        setContentView(R.layout.activity_add_medication)

        medNameInput = findViewById(R.id.medNameInput)
        medDoseInput = findViewById(R.id.medDoseInput)
        unitValueText = findViewById(R.id.unitValueText)
        timesContainer = findViewById(R.id.timesContainer)
        startDateText = findViewById(R.id.startDateText)
        endDateText = findViewById(R.id.endDateText)
        addButton = findViewById(R.id.addButton)
        deleteMedButton = findViewById(R.id.deleteMedButton)

        setupListeners()

        selectMedicationType(MedicationType.TABLET)
        selectFoodRelation(FoodRelation.NONE)
        renderDoseTimes()
        startDateText.text = getString(R.string.value_with_chevron, formatDisplayDate(startDate))
        endDateText.text = getString(R.string.no_end_date_arrow)

        val medId = editingMedicationId
        if (medId != null) {
            addButton.text = getString(R.string.save_changes)
            deleteMedButton.visibility = View.VISIBLE
            loadMedicationForEditing(medId)
        }
    }

    private fun setupListeners() {
        findViewById<View>(R.id.optionTablet).setOnClickListener { selectMedicationType(MedicationType.TABLET) }
        findViewById<View>(R.id.optionCapsule).setOnClickListener { selectMedicationType(MedicationType.CAPSULE) }
        findViewById<View>(R.id.optionLiquid).setOnClickListener { selectMedicationType(MedicationType.LIQUID) }
        findViewById<View>(R.id.optionDrops).setOnClickListener { selectMedicationType(MedicationType.DROPS) }
        findViewById<View>(R.id.optionInjection).setOnClickListener { selectMedicationType(MedicationType.INJECTION) }

        findViewById<View>(R.id.unitRow).setOnClickListener {
            val units = selectedType.units.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Select unit")
                .setItems(units) { _, which ->
                    selectedUnit = units[which]
                    unitValueText.text = getString(R.string.value_with_chevron, selectedUnit)
                }
                .show()
        }

        findViewById<View>(R.id.foodBeforeOption).setOnClickListener { selectFoodRelation(FoodRelation.BEFORE_MEALS) }
        findViewById<View>(R.id.foodAfterOption).setOnClickListener { selectFoodRelation(FoodRelation.AFTER_MEALS) }
        findViewById<View>(R.id.foodWithOption).setOnClickListener { selectFoodRelation(FoodRelation.WITH_FOOD) }
        findViewById<View>(R.id.foodNoneOption).setOnClickListener { selectFoodRelation(FoodRelation.NONE) }

        findViewById<ImageButton>(R.id.step1BackButton).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.step2BackButton).setOnClickListener { showStep(1) }
        findViewById<Button>(R.id.continueButton).setOnClickListener {
            if (validateStep1()) {
                showStep(2)
            }
        }

        findViewById<LinearLayout>(R.id.addMoreTimeRow).setOnClickListener {
            showTimePicker("12:00") { picked ->
                if (!doseTimes.contains(picked)) {
                    doseTimes.add(picked)
                    doseTimes.sort()
                    renderDoseTimes()
                }
            }
        }

        findViewById<LinearLayout>(R.id.startDateRow).setOnClickListener {
            showDatePicker(startDate) { picked ->
                startDate = picked
                startDateText.text = getString(R.string.value_with_chevron, formatDisplayDate(picked))
            }
        }
        findViewById<LinearLayout>(R.id.endDateRow).setOnClickListener {
            showDatePicker(endDate ?: startDate) { picked ->
                endDate = picked
                endDateText.text = getString(R.string.value_with_chevron, formatDisplayDate(picked))
            }
        }

        addButton.setOnClickListener { saveMedication() }
        deleteMedButton.setOnClickListener { confirmDeleteMedication() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (findViewById<View>(R.id.addStep2Container).isVisible) {
                    showStep(1)
                } else {
                    finish()
                }
            }
        })
    }

    private fun getDayToggles(): List<ToggleButton> {
        val ids = listOf(
            R.id.dayMon, R.id.dayTue, R.id.dayWed, R.id.dayThu,
            R.id.dayFri, R.id.daySat, R.id.daySun
        )
        return ids.map { findViewById(it) }
    }

    private fun loadMedicationForEditing(medId: String) {
        lifecycleScope.launch {
            try {
                val meds = firestore.loadMedications(userId)
                val med = meds.find { it.id == medId } ?: return@launch

                selectMedicationType(med.type)
                selectedUnit = med.unit
                unitValueText.text = getString(R.string.value_with_chevron, selectedUnit)

                medNameInput.setText(med.name)

                val doseText = if (med.dose % 1.0 == 0.0) med.dose.toInt().toString() else med.dose.toString()
                medDoseInput.setText(doseText)
                selectFoodRelation(med.foodRelation)

                doseTimes.clear()
                doseTimes.addAll(med.times)
                if (doseTimes.isEmpty()) {
                    doseTimes.add("08:00")
                }
                renderDoseTimes()

                val toggles = getDayToggles()
                for (i in toggles.indices) {
                    toggles[i].isChecked = (i + 1) in med.daysOfWeek
                }

                startDate = med.startDate
                startDateText.text = getString(R.string.value_with_chevron, formatDisplayDate(startDate))

                endDate = med.endDate
                endDateText.text = if (med.endDate != null) {
                    getString(R.string.value_with_chevron, formatDisplayDate(med.endDate))
                } else {
                    getString(R.string.no_end_date_arrow)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AddMedicationActivity", "Load medication failed", e)
                Toast.makeText(this@AddMedicationActivity, "Could not load medication.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun confirmDeleteMedication() {
        val medId = editingMedicationId ?: return
        AlertDialog.Builder(this)
            .setTitle("Delete Medication?")
            .setMessage("Are you sure you want to delete this medication?")
            .setPositiveButton("Delete") { _, _ ->
                deleteMedButton.isEnabled = false
                lifecycleScope.launch {
                    try {
                        firestore.deleteMedication(userId, medId)
                        Toast.makeText(this@AddMedicationActivity, "Medication deleted.", Toast.LENGTH_SHORT).show()
                        finish()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("AddMedicationActivity", "Delete medication failed", e)
                        Toast.makeText(this@AddMedicationActivity, "Failed to delete.", Toast.LENGTH_SHORT).show()
                    } finally {
                        deleteMedButton.isEnabled = true
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun selectMedicationType(type: MedicationType) {
        selectedType = type
        selectedUnit = type.units[0]
        unitValueText.text = getString(R.string.value_with_chevron, selectedUnit)

        val options = listOf(
            Triple(MedicationType.TABLET, R.id.ringTablet, R.id.checkTablet),
            Triple(MedicationType.CAPSULE, R.id.ringCapsule, R.id.checkCapsule),
            Triple(MedicationType.LIQUID, R.id.ringLiquid, R.id.checkLiquid),
            Triple(MedicationType.DROPS, R.id.ringDrops, R.id.checkDrops),
            Triple(MedicationType.INJECTION, R.id.ringInjection, R.id.checkInjection)
        )
        for ((optionType, ringId, checkId) in options) {
            val visibility = if (optionType == type) View.VISIBLE else View.INVISIBLE
            findViewById<View>(ringId).visibility = visibility
            findViewById<View>(checkId).visibility = visibility
        }
    }

    private fun selectFoodRelation(relation: FoodRelation) {
        selectedFood = relation

        val options = listOf(
            FoodRelation.BEFORE_MEALS to R.id.foodBeforeCircle,
            FoodRelation.AFTER_MEALS to R.id.foodAfterCircle,
            FoodRelation.WITH_FOOD to R.id.foodWithCircle,
            FoodRelation.NONE to R.id.foodNoneCircle
        )
        for ((optionRelation, circleId) in options) {
            findViewById<View>(circleId).isSelected = (optionRelation == relation)
        }
    }

    private fun showStep(step: Int) {
        val step1 = findViewById<View>(R.id.addStep1Container)
        val step2 = findViewById<View>(R.id.addStep2Container)
        step1.visibility = if (step == 1) View.VISIBLE else View.GONE
        step2.visibility = if (step == 2) View.VISIBLE else View.GONE
    }

    private fun validateStep1(): Boolean {
        val name = medNameInput.text.toString().trim()
        val dose = medDoseInput.text.toString().toDoubleOrNull()

        if (name.isEmpty()) {
            medNameInput.error = "Enter medication name"
            return false
        }

        if (dose == null || dose < 0.1) {
            medDoseInput.error = "Enter a valid dose"
            return false
        }
        return true
    }

    private fun renderDoseTimes() {
        timesContainer.removeAllViews()
        val density = resources.displayMetrics.density
        val padding = (14 * density).toInt()
        val darkColor = ContextCompat.getColor(this, R.color.remedi_dark)
        val mediumFont = ResourcesCompat.getFont(this, R.font.poppins_medium)
        val regularFont = ResourcesCompat.getFont(this, R.font.poppins_regular)

        for (index in doseTimes.indices) {
            val time = doseTimes[index]

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, padding, 0, padding)

            val label = TextView(this)
            label.text = getString(R.string.dose_number_label, index + 1)
            label.textSize = 15f
            label.typeface = mediumFont
            label.setTextColor(darkColor)
            label.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val value = TextView(this)
            value.text = getString(R.string.value_with_chevron, time)
            value.textSize = 15f
            value.typeface = regularFont
            value.setTextColor(darkColor)

            row.addView(label)
            row.addView(value)

            row.setOnClickListener {
                showTimePicker(time) { newTime ->
                    doseTimes[index] = newTime
                    doseTimes.sort()
                    renderDoseTimes()
                }
            }
            if (doseTimes.size > 1) {
                row.setOnLongClickListener {
                    doseTimes.removeAt(index)
                    renderDoseTimes()
                    true
                }
            }
            timesContainer.addView(row)

            val divider = View(this)
            divider.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (1 * density).toInt()
            )
            divider.setBackgroundColor(darkColor)
            timesContainer.addView(divider)
        }
    }

    private fun showTimePicker(initialTime: String, onPicked: (String) -> Unit) {
        val parts = initialTime.split(":")
        val hour = parts[0].toIntOrNull() ?: 8
        val minute = parts[1].toIntOrNull() ?: 0

        TimePickerDialog(this, { _, pickedHour, pickedMinute ->
            onPicked(String.format(Locale.US, "%02d:%02d", pickedHour, pickedMinute))
        }, hour, minute, true).show()
    }

    private fun showDatePicker(initialDate: String, onPicked: (String) -> Unit) {
        val parts = initialDate.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt() - 1
        val day = parts[2].toInt()

        DatePickerDialog(this, { _, pickedYear, pickedMonth, pickedDay ->
            onPicked(String.format(Locale.US, "%04d-%02d-%02d", pickedYear, pickedMonth + 1, pickedDay))
        }, year, month, day).show()
    }

    private fun formatDisplayDate(isoDate: String): String {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate) ?: return isoDate
        return SimpleDateFormat("d MMMM", Locale.getDefault()).format(parsed)
    }

    private fun saveMedication() {
        val selectedDays = mutableListOf<Int>()
        val toggles = getDayToggles()
        for (i in toggles.indices) {
            if (toggles[i].isChecked) {
                selectedDays.add(i + 1)
            }
        }

        if (selectedDays.isEmpty()) {
            Toast.makeText(this, "Select at least one day.", Toast.LENGTH_SHORT).show()
            return
        }

        val medication = Medication(
            editingMedicationId ?: UUID.randomUUID().toString(),
            medNameInput.text.toString().trim(),
            selectedType,
            medDoseInput.text.toString().toDouble(),
            selectedUnit,
            selectedFood,
            startDate,
            endDate,
            doseTimes.toList(),
            selectedDays,
            true
        )

        addButton.isEnabled = false
        lifecycleScope.launch {
            try {
                firestore.saveMedication(userId, medication)
                val message = if (editingMedicationId != null) "Medication updated!" else "Medication added!"
                Toast.makeText(this@AddMedicationActivity, message, Toast.LENGTH_SHORT).show()
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AddMedicationActivity", "Save medication failed", e)
                Toast.makeText(
                    this@AddMedicationActivity,
                    "Save failed. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                addButton.isEnabled = true
            }
        }
    }
}