package ib.mi.remedi

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import ib.mi.remedi.models.DoseStatus
import ib.mi.remedi.models.IntakeLog
import ib.mi.remedi.models.Medication
import ib.mi.remedi.models.MedicationType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MedicationsFragment : Fragment(R.layout.fragment_medications) {

    private val firestore = FirestoreClass()
    private lateinit var userId: String

    private lateinit var tabActiveButton: TextView
    private lateinit var tabCompletedButton: TextView
    private lateinit var medicationsListContainer: LinearLayout
    private lateinit var emptyMedsText: TextView

    private var showingActiveTab = true
    private var allMedications = listOf<Medication>()
    private var allLogs = listOf<IntakeLog>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val user = FirebaseAuth.getInstance().currentUser ?: return
        userId = user.uid

        tabActiveButton = view.findViewById(R.id.tabActiveButton)
        tabCompletedButton = view.findViewById(R.id.tabCompletedButton)
        medicationsListContainer = view.findViewById(R.id.medicationsListContainer)
        emptyMedsText = view.findViewById(R.id.emptyMedsText)

        tabActiveButton.setOnClickListener {
            showingActiveTab = true
            updateTabStyles()
            renderList()
        }

        tabCompletedButton.setOnClickListener {
            showingActiveTab = false
            updateTabStyles()
            renderList()
        }

        view.findViewById<ImageButton>(R.id.medsAddFab).setOnClickListener {
            startActivity(Intent(requireContext(), AddMedicationActivity::class.java))
        }

        updateTabStyles()
    }

    override fun onResume() {
        super.onResume()
        if (::userId.isInitialized) {
            loadData()
        }
    }

    private fun updateTabStyles() {
        val white = ContextCompat.getColor(requireContext(), R.color.remedi_white)
        val darkGreen = ContextCompat.getColor(requireContext(), R.color.remedi_dark)

        if (showingActiveTab) {
            tabActiveButton.setBackgroundResource(R.drawable.bg_tab_active)
            tabActiveButton.setTextColor(white)
            tabCompletedButton.setBackgroundResource(R.drawable.bg_tab_inactive)
            tabCompletedButton.setTextColor(darkGreen)
        } else {
            tabActiveButton.setBackgroundResource(R.drawable.bg_tab_inactive)
            tabActiveButton.setTextColor(darkGreen)
            tabCompletedButton.setBackgroundResource(R.drawable.bg_tab_active)
            tabCompletedButton.setTextColor(white)
        }
    }

    private fun loadData() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                allMedications = firestore.loadMedications(userId)
                allLogs = firestore.loadIntakeLogs(userId)
                renderList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MedicationsFragment", "Failed to load medications", e)
                context?.let { ctx ->
                    Toast.makeText(ctx, "Failed to load medications.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun renderList() {
        medicationsListContainer.removeAllViews()
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        val filteredList = mutableListOf<Medication>()
        for (med in allMedications) {
            val completedDays = countCompletedDays(med, allLogs, todayIso)
            val totalDays = countScheduledDays(med, todayIso)

            val isCompleted = totalDays > 0 && completedDays == totalDays
            if (showingActiveTab && !isCompleted) {
                filteredList.add(med)
            } else if (!showingActiveTab && isCompleted) {
                filteredList.add(med)
            }
        }

        if (filteredList.isEmpty()) {
            emptyMedsText.visibility = View.VISIBLE
            emptyMedsText.text = getString(R.string.meds_empty)
            return
        }

        emptyMedsText.visibility = View.GONE
        val inflater = LayoutInflater.from(requireContext())

        for (med in filteredList) {
            val card =
                inflater.inflate(R.layout.item_medication_card, medicationsListContainer, false)
            bindMedicationCard(card, med, todayIso)
            medicationsListContainer.addView(card)
        }
    }

    private fun countScheduledDays(med: Medication, todayIso: String): Int {
        if (med.daysOfWeek.isEmpty()) return 0

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val startDate = dateFormat.parse(med.startDate) ?: return 0

        val effectiveEndIso = if (med.endDate != null && med.endDate < todayIso) {
            med.endDate
        } else {
            todayIso
        }

        val endDate = dateFormat.parse(effectiveEndIso) ?: return 0

        val cal = Calendar.getInstance().apply {
            time = startDate
        }

        val endCal = Calendar.getInstance().apply {
            time = endDate
        }

        var totalDays = 0

        while (!cal.after(endCal)) {
            val weekday = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                7
            } else {
                cal.get(Calendar.DAY_OF_WEEK) - 1
            }

            if (weekday in med.daysOfWeek) {
                totalDays++
            }

            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        return totalDays
    }

    private fun bindMedicationCard(card: View, med: Medication, todayIso: String) {
        val iconView = card.findViewById<ImageView>(R.id.medIcon)
        val nameText = card.findViewById<TextView>(R.id.medNameText)
        val dateRangeText = card.findViewById<TextView>(R.id.medDateRangeText)
        val editButton = card.findViewById<ImageButton>(R.id.editMedButton)
        val greenFill = card.findViewById<View>(R.id.greenProgressFill)
        val daysText = card.findViewById<TextView>(R.id.daysProgressText)
        val dosesText = card.findViewById<TextView>(R.id.dosesProgressText)

        val iconRes = when (med.type) {
            MedicationType.CAPSULE -> R.drawable.ic_med_capsule
            MedicationType.TABLET -> R.drawable.ic_med_tablet
            MedicationType.LIQUID -> R.drawable.ic_med_liquid
            MedicationType.DROPS -> R.drawable.ic_med_drops
            MedicationType.INJECTION -> R.drawable.ic_med_injection
        }
        iconView.setImageResource(iconRes)

        nameText.text = med.name

        val startFormatted = formatPrettyDate(med.startDate)
        val endFormatted = if (med.endDate != null) {
            formatPrettyDate(med.endDate)
        } else {
            getString(R.string.med_ongoing_label)
        }
        dateRangeText.text = getString(R.string.med_date_range, startFormatted, endFormatted)

        var takenDoses = 0
        for (i in allLogs.indices) {
            val log = allLogs[i]
            if (log.medicationId == med.id && log.status == DoseStatus.TAKEN) {
                takenDoses++
            }
        }

        val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val startCal = Calendar.getInstance()
        startCal.time = isoFormat.parse(med.startDate) ?: Date()

        val todayCal = Calendar.getInstance()
        val elapsedMillis = todayCal.timeInMillis - startCal.timeInMillis
        val elapsedDays = maxOf(1, (TimeUnit.MILLISECONDS.toDays(elapsedMillis) + 1).toInt())

        val totalDays: Int
        if (med.endDate != null) {
            val endCal = Calendar.getInstance()
            endCal.time = isoFormat.parse(med.endDate) ?: startCal.time
            val totalMillis = endCal.timeInMillis - startCal.timeInMillis
            totalDays = maxOf(1, (TimeUnit.MILLISECONDS.toDays(totalMillis) + 1).toInt())
        } else {
            totalDays = elapsedDays
        }

        val completedDays = countCompletedDays(med, allLogs, todayIso)
        val dosesPerDay = maxOf(1, med.times.size)
        val totalDoses = totalDays * dosesPerDay

        daysText.text = getString(R.string.med_days_progress, completedDays, totalDays)
        dosesText.text = getString(R.string.med_doses_progress, takenDoses, totalDoses)

        val ratio = if (totalDays > 0) {
            (completedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        greenFill.post {
            val parent = greenFill.parent
            if (parent is View) {
                val params = greenFill.layoutParams
                params.width = (parent.width * ratio).toInt()
                greenFill.layoutParams = params
            }
        }

        editButton.setOnClickListener {
            val intent = Intent(requireContext(), AddMedicationActivity::class.java).apply {
                putExtra("EDIT_MEDICATION_ID", med.id)
            }
            startActivity(intent)
        }
    }

    private fun countCompletedDays(
        med: Medication,
        logs: List<IntakeLog>,
        todayIso: String
    ): Int {
        if (med.times.isEmpty() || med.daysOfWeek.isEmpty()) return 0

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        val startDate = dateFormat.parse(med.startDate) ?: return 0
        val effectiveEndIso = if (med.endDate != null && med.endDate < todayIso) {
            med.endDate
        } else {
            todayIso
        }
        val endDate = dateFormat.parse(effectiveEndIso) ?: return 0
        if (startDate.after(endDate)) return 0

        val logsForMed = logs.filter { it.medicationId == med.id }

        val cal = Calendar.getInstance().apply {
            time = startDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val endCal = Calendar.getInstance().apply {
            time = endDate
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        var completedDays = 0

        while (!cal.after(endCal)) {
            val weekday = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                7
            } else {
                cal.get(Calendar.DAY_OF_WEEK) - 1
            }

            if (weekday in med.daysOfWeek) {
                val dayIso = dateFormat.format(cal.time)
                var allDosesDone = true

                for (time in med.times) {
                    val scheduledAt = dateTimeFormat.parse("$dayIso $time")?.time
                    if (scheduledAt == null) {
                        allDosesDone = false
                        break
                    }

                    val matchingLog = logsForMed.find { it.scheduledAt == scheduledAt }
                    val isDone = matchingLog != null &&
                            (matchingLog.status == DoseStatus.TAKEN || matchingLog.status == DoseStatus.SKIPPED)

                    if (!isDone) {
                        allDosesDone = false
                        break
                    }
                }

                if (allDosesDone) {
                    completedDays++
                }
            }
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return completedDays
    }

    private fun formatPrettyDate(isoDate: String): String {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate) ?: return isoDate
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(parsed)
    }
}