package ib.mi.remedi

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import ib.mi.remedi.models.DoseStatus
import ib.mi.remedi.models.IntakeLog
import ib.mi.remedi.models.Medication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MedicationsFragment : Fragment(R.layout.fragment_medications) {

    private val firestore = FirestoreClass()
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private lateinit var userId: String
    private lateinit var tabActiveButton: TextView
    private lateinit var tabCompletedButton: TextView
    private lateinit var medicationsRecyclerView: RecyclerView
    private lateinit var emptyMedsText: TextView
    private lateinit var medicationAdapter: MedicationAdapter

    private var showingActiveTab = true
    private var allMedications = listOf<Medication>()
    private var allLogs = listOf<IntakeLog>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val user = FirebaseAuth.getInstance().currentUser ?: return
        userId = user.uid

        tabActiveButton = view.findViewById(R.id.tabActiveButton)
        tabCompletedButton = view.findViewById(R.id.tabCompletedButton)
        medicationsRecyclerView = view.findViewById(R.id.medicationsRecyclerView)
        emptyMedsText = view.findViewById(R.id.emptyMedsText)

        medicationAdapter = MedicationAdapter(mutableListOf()) { med ->
            val intent = Intent(requireContext(), AddMedicationActivity::class.java)
            intent.putExtra("EDIT_MEDICATION_ID", med.id)
            startActivity(intent)
        }

        medicationsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        medicationsRecyclerView.adapter = medicationAdapter

        tabActiveButton.setOnClickListener { switchTab(showActive = true) }
        tabCompletedButton.setOnClickListener { switchTab(showActive = false) }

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

    private fun switchTab(showActive: Boolean) {
        showingActiveTab = showActive
        updateTabStyles()
        renderList()
    }

    private fun updateTabStyles() {
        styleTab(tabActiveButton, isSelected = showingActiveTab)
        styleTab(tabCompletedButton, isSelected = !showingActiveTab)
    }

    private fun styleTab(tab: TextView, isSelected: Boolean) {
        val white = ContextCompat.getColor(requireContext(), R.color.remedi_white)
        val darkGreen = ContextCompat.getColor(requireContext(), R.color.remedi_dark)

        if (isSelected) {
            tab.setBackgroundResource(R.drawable.bg_tab_active)
            tab.setTextColor(white)
        } else {
            tab.setBackgroundResource(R.drawable.bg_tab_inactive)
            tab.setTextColor(darkGreen)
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
        val todayIso = isoFormat.format(Date())

        val medsToShow = allMedications.filter { med ->
            val finished = isMedicationCompleted(med, todayIso)
            if (showingActiveTab) !finished else finished
        }

        if (medsToShow.isEmpty()) {
            medicationAdapter.updateItems(emptyList())
            emptyMedsText.visibility = View.VISIBLE
            emptyMedsText.text = getString(R.string.meds_empty)
            return
        }

        emptyMedsText.visibility = View.GONE

        val cardItems = medsToShow.map { med ->
            val startText = formatPrettyDate(med.startDate)
            val endText = if (med.endDate != null) {
                formatPrettyDate(med.endDate)
            } else {
                getString(R.string.med_ongoing_label)
            }

            val completedDays = getCompletedDates(med, todayIso).size
            val takenDoses = allLogs.count { it.medicationId == med.id && it.status == DoseStatus.TAKEN }

            val lastDayIso = med.endDate ?: todayIso
            val totalDays = daysBetween(med.startDate, lastDayIso)
            val dosesPerDay = maxOf(1, med.times.size)
            val totalDoses = totalDays * dosesPerDay
            val ratio = (completedDays.toFloat() / totalDays).coerceIn(0f, 1f)

            MedicationCardItem(
                medication = med,
                dateRangeText = getString(R.string.med_date_range, startText, endText),
                completedDays = completedDays,
                totalDays = totalDays,
                takenDoses = takenDoses,
                totalDoses = totalDoses,
                ratio = ratio
            )
        }

        medicationAdapter.updateItems(cardItems)
    }

    private fun isMedicationCompleted(med: Medication, todayIso: String): Boolean {
        val endIso = med.endDate ?: return false

        val allCourseDates = getScheduledDatesForRange(med, med.startDate, endIso)
        if (allCourseDates.isEmpty()) return false

        val logsForMed = allLogs.filter { it.medicationId == med.id }
        val allTimesDone = med.times.isNotEmpty() && allCourseDates.all { dayIso ->
            isDayCompleted(med, dayIso, logsForMed)
        }

        return todayIso > endIso || allTimesDone
    }

    private fun getScheduledDates(med: Medication, todayIso: String): List<String> {
        val lastDayIso = if (med.endDate != null && med.endDate < todayIso) med.endDate else todayIso
        return getScheduledDatesForRange(med, med.startDate, lastDayIso)
    }

    private fun getScheduledDatesForRange(
        med: Medication,
        startIso: String,
        endIso: String
    ): List<String> {
        if (med.daysOfWeek.isEmpty()) return emptyList()

        val startDate = isoFormat.parse(startIso) ?: return emptyList()
        val lastDate = isoFormat.parse(endIso) ?: return emptyList()
        if (startDate.after(lastDate)) return emptyList()

        val dates = mutableListOf<String>()
        val day = Calendar.getInstance().apply { time = startDate }
        val lastDay = Calendar.getInstance().apply { time = lastDate }

        while (!day.after(lastDay)) {
            if (getWeekday(day) in med.daysOfWeek) {
                dates.add(isoFormat.format(day.time))
            }
            day.add(Calendar.DAY_OF_MONTH, 1)
        }
        return dates
    }

    private fun getCompletedDates(med: Medication, todayIso: String): List<String> {
        if (med.times.isEmpty()) return emptyList()

        val logsForMed = allLogs.filter { it.medicationId == med.id }
        return getScheduledDates(med, todayIso).filter { dayIso ->
            isDayCompleted(med, dayIso, logsForMed)
        }
    }

    private fun isDayCompleted(med: Medication, dayIso: String, logsForMed: List<IntakeLog>): Boolean {
        val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return med.times.all { time ->
            val scheduledAt = dateTimeFormat.parse("$dayIso $time")?.time
            val log = logsForMed.find { it.scheduledAt == scheduledAt }
            log != null && (log.status == DoseStatus.TAKEN || log.status == DoseStatus.SKIPPED)
        }
    }

    private fun getWeekday(calendar: Calendar): Int {
        val day = calendar.get(Calendar.DAY_OF_WEEK)
        return if (day == Calendar.SUNDAY) 7 else day - 1
    }

    private fun daysBetween(startIso: String, endIso: String): Int {
        val start = isoFormat.parse(startIso) ?: return 1
        val end = isoFormat.parse(endIso) ?: return 1
        val days = TimeUnit.MILLISECONDS.toDays(end.time - start.time).toInt() + 1
        return maxOf(1, days)
    }

    private fun formatPrettyDate(isoDate: String): String {
        val parsed = isoFormat.parse(isoDate) ?: return isoDate
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(parsed)
    }
}