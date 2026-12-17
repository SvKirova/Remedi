package ib.mi.remedi

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import ib.mi.remedi.models.DoseStatus
import ib.mi.remedi.models.FoodRelation
import ib.mi.remedi.models.IntakeLog
import ib.mi.remedi.models.Medication
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DoseItem(
    val medication: Medication,
    val scheduledAt: Long,
    val log: IntakeLog?
)

class DoseAdapter(
    private val items: MutableList<DoseItem>,
    private val onTakeClick: (DoseItem) -> Unit,
    private val onSkipClick: (DoseItem) -> Unit,
    private val onAddNoteClick: (DoseItem) -> Unit
) : RecyclerView.Adapter<DoseAdapter.DoseViewHolder>() {

    class DoseViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val statusIcon: ImageView = itemView.findViewById(R.id.statusIcon)
        val nameText: TextView = itemView.findViewById(R.id.nameText)
        val detailText: TextView = itemView.findViewById(R.id.detailText)
        val noteText: TextView = itemView.findViewById(R.id.noteText)
        val takeButton: Button = itemView.findViewById(R.id.takeButton)
        val skipButton: Button = itemView.findViewById(R.id.skipButton)
        val addNoteButton: Button = itemView.findViewById(R.id.addNoteButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DoseViewHolder {
        val itemView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_dose, parent, false)
        return DoseViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: DoseViewHolder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context
        val med = item.medication
        val log = item.log
        val status = log?.status ?: DoseStatus.PENDING

        val timeText = SimpleDateFormat("HH:mm", Locale.US).format(Date(item.scheduledAt))
        val doseNumber = if (med.dose % 1.0 == 0.0) {
            med.dose.toInt().toString()
        } else {
            med.dose.toString()
        }

        holder.nameText.text = med.name

        var detailLine = "$timeText · $doseNumber ${med.unit}"
        if (med.foodRelation != FoodRelation.NONE) {
            detailLine += " · ${med.foodRelation.label}"
        }
        holder.detailText.text = detailLine

        val note = log?.note?.trim().orEmpty()
        if (status == DoseStatus.TAKEN && note.isNotEmpty()) {
            holder.noteText.text = note
            holder.noteText.visibility = View.VISIBLE
        } else {
            holder.noteText.visibility = View.GONE
        }

        when (status) {
            DoseStatus.PENDING -> {
                holder.statusIcon.setImageResource(R.drawable.ic_schedule)
                holder.statusIcon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_clock))
            }
            DoseStatus.TAKEN -> {
                holder.statusIcon.setImageResource(R.drawable.ic_check_circle)
                holder.statusIcon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_dark))
            }
            DoseStatus.SKIPPED -> {
                holder.statusIcon.setImageResource(R.drawable.ic_cancel)
                holder.statusIcon.setColorFilter(ContextCompat.getColor(context, R.color.remedi_dark))
            }
        }

        holder.takeButton.visibility = if (status == DoseStatus.PENDING) View.VISIBLE else View.GONE
        holder.skipButton.visibility = if (status == DoseStatus.PENDING) View.VISIBLE else View.GONE
        holder.addNoteButton.visibility = if (status == DoseStatus.TAKEN) View.VISIBLE else View.GONE

        holder.takeButton.setOnClickListener { onTakeClick(item) }
        holder.skipButton.setOnClickListener { onSkipClick(item) }
        holder.addNoteButton.setOnClickListener { onAddNoteClick(item) }
    }

    override fun getItemCount(): Int = items.size

    @SuppressLint("NotifyDataSetChanged")
    fun updateItems(newItems: List<DoseItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }
}