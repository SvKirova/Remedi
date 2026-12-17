package ib.mi.remedi

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ib.mi.remedi.models.Medication
import ib.mi.remedi.models.MedicationType

data class MedicationCardItem(
    val medication: Medication,
    val dateRangeText: String,
    val completedDays: Int,
    val totalDays: Int,
    val takenDoses: Int,
    val totalDoses: Int,
    val ratio: Float
)

class MedicationAdapter(
    private val items: MutableList<MedicationCardItem>,
    private val onEditClick: (Medication) -> Unit
) : RecyclerView.Adapter<MedicationAdapter.MedicationViewHolder>() {

    class MedicationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val medIcon: ImageView = itemView.findViewById(R.id.medIcon)
        val medNameText: TextView = itemView.findViewById(R.id.medNameText)
        val medDateRangeText: TextView = itemView.findViewById(R.id.medDateRangeText)
        val daysProgressText: TextView = itemView.findViewById(R.id.daysProgressText)
        val dosesProgressText: TextView = itemView.findViewById(R.id.dosesProgressText)
        val greenProgressFill: View = itemView.findViewById(R.id.greenProgressFill)
        val editMedButton: ImageButton = itemView.findViewById(R.id.editMedButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MedicationViewHolder {
        val itemView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_medication_card, parent, false)
        return MedicationViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: MedicationViewHolder, position: Int) {
        val cardItem = items[position]
        val med = cardItem.medication
        val context = holder.itemView.context

        holder.medIcon.setImageResource(getIconForType(med.type))
        holder.medNameText.text = med.name
        holder.medDateRangeText.text = cardItem.dateRangeText

        holder.daysProgressText.text =
            context.getString(R.string.med_days_progress, cardItem.completedDays, cardItem.totalDays)
        holder.dosesProgressText.text =
            context.getString(R.string.med_doses_progress, cardItem.takenDoses, cardItem.totalDoses)

        val isFull = cardItem.ratio >= 0.999f
        holder.greenProgressFill.setBackgroundResource(
            if (isFull) {
                R.drawable.bg_med_progress_green_full
            } else {
                R.drawable.bg_med_progress_green_fill
            }
        )

        holder.greenProgressFill.post {
            val parent = holder.greenProgressFill.parent
            if (parent is View) {
                val params = holder.greenProgressFill.layoutParams
                params.width = if (isFull) {
                    parent.width
                } else {
                    (parent.width * cardItem.ratio).toInt()
                }
                holder.greenProgressFill.layoutParams = params
            }
        }

        holder.editMedButton.setOnClickListener {
            onEditClick(med)
        }
    }

    override fun getItemCount(): Int = items.size

    @SuppressLint("NotifyDataSetChanged")
    fun updateItems(newItems: List<MedicationCardItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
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
}