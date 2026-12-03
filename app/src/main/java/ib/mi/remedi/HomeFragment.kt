package ib.mi.remedi

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var progressText: TextView
    private lateinit var dayProgress: ProgressBar
    private lateinit var doseContainer: LinearLayout
    private lateinit var emptyText: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        progressText = view.findViewById(R.id.progressText)
        dayProgress = view.findViewById(R.id.dayProgress)
        doseContainer = view.findViewById(R.id.doseContainer)
        emptyText = view.findViewById(R.id.emptyText)

        val today = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date())
        view.findViewById<TextView>(R.id.titleText).text =
            getString(R.string.home_title_today, today)
        renderDoses()
    }

    private fun renderDoses() {
        doseContainer.removeAllViews()
        val doses = MedicationStore.dosesFor(DateUtils.today())
        val inflater = LayoutInflater.from(requireContext())
        for (dose in doses) {
            val row = inflater.inflate(R.layout.item_dose, doseContainer, false)
            bindDose(row, dose)
            doseContainer.addView(row)
        }
        emptyText.visibility = if (doses.isEmpty()) View.VISIBLE else View.GONE
        updateProgress(doses)
    }

    private fun bindDose(row: View, dose: DoseItem) {
        val context = requireContext()
        val icon = row.findViewById<ImageView>(R.id.statusIcon)
        val take = row.findViewById<Button>(R.id.takeButton)
        val skip = row.findViewById<Button>(R.id.skipButton)
        val note = row.findViewById<Button>(R.id.addNoteButton)

        row.findViewById<TextView>(R.id.nameText).text = dose.name
        row.findViewById<TextView>(R.id.detailText).text =
            getString(R.string.dose_detail, dose.time, dose.amount)

        when (dose.status) {
            DoseStatus.PENDING -> {
                icon.setImageResource(R.drawable.ic_schedule)
                icon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_clock))
                icon.contentDescription = getString(R.string.dose_status_pending)
            }
            DoseStatus.TAKEN -> {
                icon.setImageResource(R.drawable.ic_check_circle)
                icon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_dark))
                icon.contentDescription = getString(R.string.dose_status_taken)
            }
            DoseStatus.SKIPPED -> {
                icon.setImageResource(R.drawable.ic_cancel)
                icon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_dark))
                icon.contentDescription = getString(R.string.dose_status_skipped)
            }
        }

        val pending = dose.status == DoseStatus.PENDING
        take.visibility = if (pending) View.VISIBLE else View.GONE
        skip.visibility = if (pending) View.VISIBLE else View.GONE
        note.visibility = if (pending) View.GONE else View.VISIBLE

        take.contentDescription = getString(R.string.dose_take_desc, dose.name)
        skip.contentDescription = getString(R.string.dose_skip_desc, dose.name)
        note.contentDescription = getString(R.string.dose_note_desc, dose.name)

        take.setOnClickListener {
            MedicationStore.setStatus(dose, DoseStatus.TAKEN)
            renderDoses()
        }
        skip.setOnClickListener {
            MedicationStore.setStatus(dose, DoseStatus.SKIPPED)
            renderDoses()
        }
        note.setOnClickListener { showNoteDialog(dose) }
    }

    private fun showNoteDialog(dose: DoseItem) {
        val context = requireContext()
        val input = EditText(context).apply {
            setText(dose.note ?: "")
            hint = getString(R.string.dose_note_hint)
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val pad = (20 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(context).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }

        AlertDialog.Builder(context)
            .setTitle(getString(R.string.dose_note_title, dose.name))
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                MedicationStore.setNote(dose, input.text.toString())
                renderDoses()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateProgress(doses: List<DoseItem>) {
        val total = doses.size
        val taken = doses.count { it.status == DoseStatus.TAKEN }
        dayProgress.max = maxOf(total, 1)
        dayProgress.progress = taken
        progressText.text = getString(R.string.home_progress, taken, total)
    }
}