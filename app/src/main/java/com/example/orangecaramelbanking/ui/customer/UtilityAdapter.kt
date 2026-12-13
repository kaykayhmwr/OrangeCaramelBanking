package com.example.orangecaramelbanking.ui.customer

import android.view.View
import android.view.ViewGroup
import com.example.orangecaramelbanking.R

data class UtilityItem(
    val icon: String,
    val title: String,
    val description: String,
    val utilityType: UtilityType
)

class UtilitiesAdapter(
    private val utilities: List<UtilityItem>,
    private val onItemClick: (UtilityItem) -> Unit
) : androidx.recyclerview.widget.RecyclerView.Adapter<UtilitiesAdapter.ViewHolder>() {

    class ViewHolder(view: View) : androidx.recyclerview.widget.RecyclerView.ViewHolder(view) {
        val icon: android.widget.TextView = view.findViewById(R.id.txtIcon)
        val title: android.widget.TextView = view.findViewById(R.id.txtTitle)
        val description: android.widget.TextView = view.findViewById(R.id.txtDescription)
        val cardView: androidx.cardview.widget.CardView = view.findViewById(R.id.cardUtility)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = android.view.LayoutInflater.from(parent.context)
            .inflate(R.layout.item_utility, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val utility = utilities[position]
        holder.icon.text = utility.icon
        holder.title.text = utility.title
        holder.description.text = utility.description

        holder.cardView.setOnClickListener {
            onItemClick(utility)
        }
    }

    override fun getItemCount(): Int = utilities.size
}