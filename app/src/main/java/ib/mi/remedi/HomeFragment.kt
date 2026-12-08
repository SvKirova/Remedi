package ib.mi.remedi

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import ib.mi.remedi.models.DoseStatus
import ib.mi.remedi.models.FoodRelation
import ib.mi.remedi.models.IntakeLog
import ib.mi.remedi.models.Medication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class HomeFragment : Fragment(R.layout.fragment_home) {

    private val firestore = FirestoreClass()
    private lateinit var userId: String

    private lateinit var progressText: TextView
    private lateinit var dayProgress: ProgressBar
    private lateinit var doseContainer: LinearLayout
    private lateinit var emptyText: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val user = FirebaseAuth.getInstance().currentUser ?: return
        userId = user.uid

        progressText = view.findViewById(R.id.progressText)
        dayProgress = view.findViewById(R.id.dayProgress)
        doseContainer = view.findViewById(R.id.doseContainer)
        emptyText = view.findViewById(R.id.emptyText)

        val todayLabel = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date())
        view.findViewById<TextView>(R.id.titleText).text =
            getString(R.string.home_title_today, todayLabel)

        view.findViewById<ImageButton>(R.id.addMedicationFab).setOnClickListener {
            startActivity(Intent(requireContext(), AddMedicationActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (::userId.isInitialized) {
            loadDoses()
        }
    }

    private fun loadDoses() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val medications = firestore.loadMedications(userId)
                val logs = firestore.loadIntakeLogs(userId)
                showTodayDoses(medications, logs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HomeFragment", "Failed to load doses", e)
                context?.let { ctx ->
                    Toast.makeText(ctx, "Failed to load medications.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showTodayDoses(medications: List<Medication>, logs: List<IntakeLog>) {
        val now = Calendar.getInstance()
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now.time)

        val todayWeekday = if (now.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
            7
        } else {
            now.get(Calendar.DAY_OF_WEEK) - 1
        }

        val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val todayDoses = mutableListOf<Triple<Medication, Long, IntakeLog?>>()

        for (med in medications) {
            val isWithinDates = todayIso >= med.startDate &&
                    (med.endDate == null || todayIso <= med.endDate)
            val isTodayScheduled = todayWeekday in med.daysOfWeek

            if (med.active && isWithinDates && isTodayScheduled) {
                for (time in med.times) {
                    val scheduledDate = dateTimeFormat.parse("$todayIso $time")
                    if (scheduledDate != null) {
                        val scheduledAt = scheduledDate.time
                        val matchingLog = logs.firstOrNull {
                            it.medicationId == med.id && it.scheduledAt == scheduledAt
                        }
                        todayDoses.add(Triple(med, scheduledAt, matchingLog))
                    }
                }
            }
        }

        todayDoses.sortBy { it.second }

        doseContainer.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        var takenCount = 0

        for ((med, scheduledAt, log) in todayDoses) {
            if (log != null && log.status == DoseStatus.TAKEN) {
                takenCount++
            }
            val row = inflater.inflate(R.layout.item_dose, doseContainer, false)
            bindDoseRow(row, med, scheduledAt, log)
            doseContainer.addView(row)
        }

        emptyText.visibility = if (todayDoses.isEmpty()) View.VISIBLE else View.GONE

        dayProgress.max = if (todayDoses.isEmpty()) 1 else todayDoses.size
        dayProgress.progress = takenCount
        progressText.text = getString(R.string.home_progress, takenCount, todayDoses.size)
    }

    private fun bindDoseRow(
        row: View,
        med: Medication,
        scheduledAt: Long,
        log: IntakeLog?
    ) {
        val context = requireContext()
        val icon = row.findViewById<ImageView>(R.id.statusIcon)
        val noteText = row.findViewById<TextView>(R.id.noteText)
        val takeButton = row.findViewById<Button>(R.id.takeButton)
        val skipButton = row.findViewById<Button>(R.id.skipButton)
        val addNoteButton = row.findViewById<Button>(R.id.addNoteButton)

        val status = log?.status ?: DoseStatus.PENDING
        val timeText = SimpleDateFormat("HH:mm", Locale.US).format(Date(scheduledAt))
        val doseNumber = if (med.dose % 1.0 == 0.0) {
            med.dose.toInt().toString()
        } else {
            med.dose.toString()
        }

        row.findViewById<TextView>(R.id.nameText).text = med.name

        var detailLine = "$timeText · $doseNumber ${med.unit}"
        if (med.foodRelation != FoodRelation.NONE) {
            detailLine += " · ${med.foodRelation.label}"
        }
        row.findViewById<TextView>(R.id.detailText).text = detailLine

        val note = log?.note?.trim().orEmpty()
        if (status == DoseStatus.TAKEN && note.isNotEmpty()) {
            noteText.text = note
            noteText.visibility = View.VISIBLE
        } else {
            noteText.visibility = View.GONE
        }

        when (status) {
            DoseStatus.PENDING -> {
                icon.setImageResource(R.drawable.ic_schedule)
                icon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_clock))
            }
            DoseStatus.TAKEN -> {
                icon.setImageResource(R.drawable.ic_check_circle)
                icon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_dark))
            }
            DoseStatus.SKIPPED -> {
                icon.setImageResource(R.drawable.ic_cancel)
                icon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_dark))
            }
        }

        takeButton.visibility = if (status == DoseStatus.PENDING) View.VISIBLE else View.GONE
        skipButton.visibility = if (status == DoseStatus.PENDING) View.VISIBLE else View.GONE
        addNoteButton.visibility = if (status == DoseStatus.TAKEN) View.VISIBLE else View.GONE

        takeButton.setOnClickListener {
            saveDoseStatus(med, scheduledAt, log, DoseStatus.TAKEN)
        }
        skipButton.setOnClickListener {
            saveDoseStatus(med, scheduledAt, log, DoseStatus.SKIPPED)
        }
        addNoteButton.setOnClickListener {
            showNoteDialog(med.name, log)
        }
    }

    private fun saveDoseStatus(
        medication: Medication,
        scheduledAt: Long,
        existingLog: IntakeLog?,
        newStatus: DoseStatus
    ) {
        val logId = existingLog?.id ?: "${medication.id}_$scheduledAt"
        val takenTime = if (newStatus == DoseStatus.TAKEN) System.currentTimeMillis() else null
        val savedNote = if (newStatus == DoseStatus.TAKEN && existingLog != null) existingLog.note else ""

        val log = IntakeLog(
            logId,
            medication.id,
            scheduledAt,
            takenTime,
            newStatus,
            savedNote
        )

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                firestore.saveIntakeLog(userId, log)
                loadDoses()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HomeFragment", "Failed to update dose status", e)
                context?.let { ctx ->
                    Toast.makeText(ctx, "Failed to update status.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showNoteDialog(medName: String, log: IntakeLog?) {
        if (log == null) return
        val context = requireContext()

        val input = EditText(context).apply {
            setText(log.note)
            hint = getString(R.string.dose_note_hint)
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val pad = (20 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(context).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }

        AlertDialog.Builder(context)
            .setTitle(getString(R.string.dose_note_title, medName))
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val text = input.text.toString().trim()
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        firestore.updateIntakeLogFields(userId, log.id, mapOf("note" to text))
                        loadDoses()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("HomeFragment", "Failed to save note", e)
                        Toast.makeText(context, "Failed to save note.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}