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
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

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
        medicationsListContainer.removeAllViews()
        val todayIso = isoFormat.format(Date())

        val medsToShow = allMedications.filter { med ->
            val finished = isMedicationCompleted(med, todayIso)
            if (showingActiveTab) !finished else finished
        }

        if (medsToShow.isEmpty()) {
            emptyMedsText.visibility = View.VISIBLE
            emptyMedsText.text = getString(R.string.meds_empty)
            return
        }

        emptyMedsText.visibility = View.GONE
        val inflater = LayoutInflater.from(requireContext())

        for (med in medsToShow) {
            val card = inflater.inflate(R.layout.item_medication_card, medicationsListContainer, false)
            bindMedicationCard(card, med, todayIso)
            medicationsListContainer.addView(card)
        }
    }

    private fun bindMedicationCard(card: View, med: Medication, todayIso: String) {
        card.findViewById<ImageView>(R.id.medIcon).setImageResource(getIconForType(med.type))
        card.findViewById<TextView>(R.id.medNameText).text = med.name

        val startText = formatPrettyDate(med.startDate)
        val endText = if (med.endDate != null) {
            formatPrettyDate(med.endDate)
        } else {
            getString(R.string.med_ongoing_label)
        }
        card.findViewById<TextView>(R.id.medDateRangeText).text =
            getString(R.string.med_date_range, startText, endText)

        val completedDays = getCompletedDates(med, todayIso).size
        val takenDoses = allLogs.count { it.medicationId == med.id && it.status == DoseStatus.TAKEN }

        val lastDayIso = med.endDate ?: todayIso
        val totalDays = daysBetween(med.startDate, lastDayIso)
        val dosesPerDay = maxOf(1, med.times.size)
        val totalDoses = totalDays * dosesPerDay

        card.findViewById<TextView>(R.id.daysProgressText).text =
            getString(R.string.med_days_progress, completedDays, totalDays)
        card.findViewById<TextView>(R.id.dosesProgressText).text =
            getString(R.string.med_doses_progress, takenDoses, totalDoses)

        val ratio = (completedDays.toFloat() / totalDays).coerceIn(0f, 1f)
        val greenFill = card.findViewById<View>(R.id.greenProgressFill)
        greenFill.post {
            val parent = greenFill.parent
            if (parent is View) {
                val params = greenFill.layoutParams
                params.width = (parent.width * ratio).toInt()
                greenFill.layoutParams = params
            }
        }

        card.findViewById<ImageButton>(R.id.editMedButton).setOnClickListener {
            val intent = Intent(requireContext(), AddMedicationActivity::class.java)
            intent.putExtra("EDIT_MEDICATION_ID", med.id)
            startActivity(intent)
        }
    }

    private fun getIconForType(type: MedicationType): Int {
        return when (type) {
            MedicationType.CAPSULE -> R.drawable.ic_med_capsule
            MedicationType.TABLET -> R.drawable.ic_med_tablet
            MedicationType.LIQUID -> R.drawable.ic_med_liquid
            MedicationType.DROPS -> R.drawable.ic_med_drops
            MedicationType.INJECTION -> R.drawable.ic_med_injection
        }
    }

    private fun isMedicationCompleted(med: Medication, todayIso: String): Boolean {
        val scheduledDays = getScheduledDates(med, todayIso).size
        val completedDays = getCompletedDates(med, todayIso).size
        return scheduledDays > 0 && completedDays == scheduledDays
    }

    private fun getScheduledDates(med: Medication, todayIso: String): List<String> {
        if (med.daysOfWeek.isEmpty()) return emptyList()

        val startDate = isoFormat.parse(med.startDate) ?: return emptyList()

        val lastDayIso = if (med.endDate != null && med.endDate < todayIso) med.endDate else todayIso
        val lastDate = isoFormat.parse(lastDayIso) ?: return emptyList()

        val dates = mutableListOf<String>()
        val day = Calendar.getInstance()
        day.time = startDate

        val lastDay = Calendar.getInstance()
        lastDay.time = lastDate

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