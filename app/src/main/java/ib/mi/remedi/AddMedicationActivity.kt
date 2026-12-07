package ib.mi.remedi

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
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
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import ib.mi.remedi.models.FoodRelation
import ib.mi.remedi.models.Medication
import ib.mi.remedi.models.MedicationType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import androidx.core.view.isVisible

class AddMedicationActivity : AppCompatActivity() {
    private val firestore = FirestoreClass()
    private lateinit var userId: String
    private var editingMedicationId: String? = null

    private lateinit var step1Container: View
    private lateinit var step2Container: View
    private lateinit var medNameInput: EditText
    private lateinit var medDoseInput: EditText
    private lateinit var unitValueText: TextView
    private lateinit var timesContainer: LinearLayout
    private lateinit var dayToggles: List<ToggleButton>
    private lateinit var startDateText: TextView
    private lateinit var endDateText: TextView
    private lateinit var addButton: Button
    private lateinit var deleteMedButton: Button

    private lateinit var ringTablet: View
    private lateinit var checkTablet: View
    private lateinit var ringCapsule: View
    private lateinit var checkCapsule: View
    private lateinit var ringLiquid: View
    private lateinit var checkLiquid: View
    private lateinit var ringDrops: View
    private lateinit var checkDrops: View
    private lateinit var ringInjection: View
    private lateinit var checkInjection: View

    private lateinit var foodBeforeCircle: View
    private lateinit var foodAfterCircle: View
    private lateinit var foodWithCircle: View
    private lateinit var foodNoneCircle: View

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

        bindViews()
        setupListeners()

        selectMedicationType(MedicationType.TABLET)
        selectFoodRelation(FoodRelation.NONE)
        renderDoseTimes()
        startDateText.text = getString(R.string.value_with_chevron, formatDisplayDate(startDate))
        endDateText.text = getString(R.string.no_end_date_arrow)

        if (editingMedicationId != null) {
            addButton.text = getString(R.string.save_changes)
            deleteMedButton.visibility = View.VISIBLE
            loadMedicationForEditing(editingMedicationId!!)
        }
    }

    private fun bindViews() {
        step1Container = findViewById(R.id.addStep1Container)
        step2Container = findViewById(R.id.addStep2Container)

        ringTablet = findViewById(R.id.ringTablet)
        checkTablet = findViewById(R.id.checkTablet)
        ringCapsule = findViewById(R.id.ringCapsule)
        checkCapsule = findViewById(R.id.checkCapsule)
        ringLiquid = findViewById(R.id.ringLiquid)
        checkLiquid = findViewById(R.id.checkLiquid)
        ringDrops = findViewById(R.id.ringDrops)
        checkDrops = findViewById(R.id.checkDrops)
        ringInjection = findViewById(R.id.ringInjection)
        checkInjection = findViewById(R.id.checkInjection)

        medNameInput = findViewById(R.id.medNameInput)
        medDoseInput = findViewById(R.id.medDoseInput)
        unitValueText = findViewById(R.id.unitValueText)

        foodBeforeCircle = findViewById(R.id.foodBeforeCircle)
        foodAfterCircle = findViewById(R.id.foodAfterCircle)
        foodWithCircle = findViewById(R.id.foodWithCircle)
        foodNoneCircle = findViewById(R.id.foodNoneCircle)

        timesContainer = findViewById(R.id.timesContainer)
        dayToggles = listOf(
            findViewById(R.id.dayMon),
            findViewById(R.id.dayTue),
            findViewById(R.id.dayWed),
            findViewById(R.id.dayThu),
            findViewById(R.id.dayFri),
            findViewById(R.id.daySat),
            findViewById(R.id.daySun)
        )
        startDateText = findViewById(R.id.startDateText)
        endDateText = findViewById(R.id.endDateText)
        addButton = findViewById(R.id.addButton)
        deleteMedButton = findViewById(R.id.deleteMedButton)
    }

    private fun loadMedicationForEditing(medId: String) {
        lifecycleScope.launch {
            try {
                val meds = firestore.loadMedications(userId)
                var target: Medication? = null
                for (m in meds) {
                    if (m.id == medId) {
                        target = m
                        break
                    }
                }
                if (target == null) return@launch

                selectMedicationType(target.type)
                selectedUnit = target.unit
                unitValueText.text = getString(R.string.value_with_chevron, selectedUnit)

                medNameInput.setText(target.name)
                val doseStr = if (target.dose % 1.0 == 0.0) {
                    target.dose.toInt().toString()
                } else {
                    target.dose.toString()
                }
                medDoseInput.setText(doseStr)
                selectFoodRelation(target.foodRelation)

                doseTimes.clear()
                doseTimes.addAll(target.times)
                if (doseTimes.isEmpty()) {
                    doseTimes.add("08:00")
                }
                renderDoseTimes()

                for (i in dayToggles.indices) {
                    dayToggles[i].isChecked = (i + 1) in target.daysOfWeek
                }

                startDate = target.startDate
                startDateText.text =
                    getString(R.string.value_with_chevron, formatDisplayDate(startDate))

                endDate = target.endDate
                endDateText.text = if (endDate != null) {
                    getString(R.string.value_with_chevron, formatDisplayDate(endDate!!))
                } else {
                    getString(R.string.no_end_date_arrow)
                }
            } catch (_: Exception) {
                Toast.makeText(
                    this@AddMedicationActivity,
                    "Could not load medication.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun setupListeners() {
        findViewById<View>(R.id.optionTablet).setOnClickListener {
            selectMedicationType(
                MedicationType.TABLET
            )
        }
        findViewById<View>(R.id.optionCapsule).setOnClickListener {
            selectMedicationType(
                MedicationType.CAPSULE
            )
        }
        findViewById<View>(R.id.optionLiquid).setOnClickListener {
            selectMedicationType(
                MedicationType.LIQUID
            )
        }
        findViewById<View>(R.id.optionDrops).setOnClickListener {
            selectMedicationType(
                MedicationType.DROPS
            )
        }
        findViewById<View>(R.id.optionInjection).setOnClickListener {
            selectMedicationType(
                MedicationType.INJECTION
            )
        }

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

        findViewById<View>(R.id.foodBeforeOption).setOnClickListener {
            selectFoodRelation(
                FoodRelation.BEFORE_MEALS
            )
        }
        findViewById<View>(R.id.foodAfterOption).setOnClickListener {
            selectFoodRelation(
                FoodRelation.AFTER_MEALS
            )
        }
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
                startDateText.text =
                    getString(R.string.value_with_chevron, formatDisplayDate(startDate))
            }
        }

        findViewById<LinearLayout>(R.id.endDateRow).setOnClickListener {
            val initial = endDate ?: startDate
            showDatePicker(initial) { picked ->
                endDate = picked
                endDateText.text = getString(R.string.value_with_chevron, formatDisplayDate(picked))
            }
        }

        addButton.setOnClickListener {
            saveMedication()
        }

        deleteMedButton.setOnClickListener {
            confirmDeleteMedication()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (step2Container.isVisible) {
                    showStep(1)
                } else {
                    finish()
                }
            }
        })
    }

    private fun confirmDeleteMedication() {
        val medId = editingMedicationId ?: return
        AlertDialog.Builder(this)
            .setTitle("Delete Medication?")
            .setMessage("Are you sure you want to delete this medication?")
            .setPositiveButton("Delete") { _, _ ->
                lifecycleScope.launch {
                    try {
                        firestore.deleteMedication(userId, medId)
                        Toast.makeText(
                            this@AddMedicationActivity,
                            "Medication deleted.",
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    } catch (_: Exception) {
                        Toast.makeText(
                            this@AddMedicationActivity,
                            "Failed to delete.",
                            Toast.LENGTH_SHORT
                        ).show()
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

        ringTablet.visibility = if (type == MedicationType.TABLET) View.VISIBLE else View.INVISIBLE
        checkTablet.visibility = if (type == MedicationType.TABLET) View.VISIBLE else View.INVISIBLE

        ringCapsule.visibility =
            if (type == MedicationType.CAPSULE) View.VISIBLE else View.INVISIBLE
        checkCapsule.visibility =
            if (type == MedicationType.CAPSULE) View.VISIBLE else View.INVISIBLE

        ringLiquid.visibility = if (type == MedicationType.LIQUID) View.VISIBLE else View.INVISIBLE
        checkLiquid.visibility = if (type == MedicationType.LIQUID) View.VISIBLE else View.INVISIBLE

        ringDrops.visibility = if (type == MedicationType.DROPS) View.VISIBLE else View.INVISIBLE
        checkDrops.visibility = if (type == MedicationType.DROPS) View.VISIBLE else View.INVISIBLE

        ringInjection.visibility =
            if (type == MedicationType.INJECTION) View.VISIBLE else View.INVISIBLE
        checkInjection.visibility =
            if (type == MedicationType.INJECTION) View.VISIBLE else View.INVISIBLE
    }

    private fun selectFoodRelation(relation: FoodRelation) {
        selectedFood = relation
        foodBeforeCircle.isSelected = (relation == FoodRelation.BEFORE_MEALS)
        foodAfterCircle.isSelected = (relation == FoodRelation.AFTER_MEALS)
        foodWithCircle.isSelected = (relation == FoodRelation.WITH_FOOD)
        foodNoneCircle.isSelected = (relation == FoodRelation.NONE)
    }

    private fun showStep(step: Int) {
        if (step == 1) {
            step1Container.visibility = View.VISIBLE
            step2Container.visibility = View.GONE
        } else {
            step1Container.visibility = View.GONE
            step2Container.visibility = View.VISIBLE
        }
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
        val pad = (14 * density).toInt()
        val darkColor = ContextCompat.getColor(this, R.color.remedi_dark)
        val mediumFont = ResourcesCompat.getFont(this, R.font.poppins_medium)
        val regularFont = ResourcesCompat.getFont(this, R.font.poppins_regular)

        for (index in doseTimes.indices) {
            val time = doseTimes[index]

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, pad, 0, pad)

            val label = TextView(this)
            label.text = getString(R.string.dose_number_label, index + 1)
            label.textSize = 15f
            label.typeface = mediumFont
            label.setTextColor(darkColor)
            label.layoutParams =
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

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
            val formatted = String.format(Locale.US, "%02d:%02d", pickedHour, pickedMinute)
            onPicked(formatted)
        }, hour, minute, true).show()
    }

    private fun showDatePicker(initialDate: String, onPicked: (String) -> Unit) {
        val parts = initialDate.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt() - 1
        val day = parts[2].toInt()

        DatePickerDialog(this, { _, pickedYear, pickedMonth, pickedDay ->
            val formatted =
                String.format(Locale.US, "%04d-%02d-%02d", pickedYear, pickedMonth + 1, pickedDay)
            onPicked(formatted)
        }, year, month, day).show()
    }

    private fun formatDisplayDate(isoDate: String): String {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate) ?: return isoDate
        return SimpleDateFormat("d MMMM", Locale.getDefault()).format(parsed)
    }

    private fun saveMedication() {
        val selectedDays = mutableListOf<Int>()
        for (i in dayToggles.indices) {
            if (dayToggles[i].isChecked) {
                selectedDays.add(i + 1)
            }
        }

        if (selectedDays.isEmpty()) {
            Toast.makeText(this, "Select at least one day.", Toast.LENGTH_SHORT).show()
            return
        }

        val id = editingMedicationId ?: UUID.randomUUID().toString()
        val name = medNameInput.text.toString().trim()
        val dose = medDoseInput.text.toString().toDouble()

        val medication = Medication(
            id,
            name,
            selectedType,
            dose,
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
                val msg =
                    if (editingMedicationId != null) "Medication updated!" else "Medication added!"
                Toast.makeText(this@AddMedicationActivity, msg, Toast.LENGTH_SHORT).show()
                finish()
            } catch (e: Exception) {
                Toast.makeText(this@AddMedicationActivity, "Error: ${e.message}", Toast.LENGTH_LONG)
                    .show()
                addButton.isEnabled = true
            }
        }
    }
}