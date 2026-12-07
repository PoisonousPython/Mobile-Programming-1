package com.example.cityguide.ui.map

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.cityguide.data.Place
import com.example.cityguide.databinding.ItemSearchResultBinding

/**
 * RecyclerView adapter that shows the live search results below the search
 * bar on the ExploreMapScreen. Tapping a row selects that place on the map.
 */
class SearchResultAdapter(
    private var places: List<Place> = emptyList(),
    private val onClick: (Place) -> Unit
) : RecyclerView.Adapter<SearchResultAdapter.Holder>() {

    class Holder(val binding: ItemSearchResultBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemSearchResultBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun getItemCount(): Int = places.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val place = places[position]
        holder.binding.txtResultName.text = place.name
        holder.binding.txtResultAddress.text =
            if (place.isEvent && place.eventDate != null) place.eventDate else place.address
        holder.binding.txtResultCategory.text = place.category.displayName
        holder.binding.root.setOnClickListener { onClick(place) }
    }

    /** Replaces the whole result list. */
    fun submit(newList: List<Place>) {
        places = newList
        notifyDataSetChanged()
    }
}
