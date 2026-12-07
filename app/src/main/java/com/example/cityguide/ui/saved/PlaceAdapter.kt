package com.example.cityguide.ui.saved

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.cityguide.R
import com.example.cityguide.data.Place
import com.example.cityguide.data.DataRepository
import com.example.cityguide.databinding.ItemPlaceBinding
import com.example.cityguide.util.ImageStore

/**
 * RecyclerView adapter used by the Saved Places screen (Favorites and My
 * Places tabs) and reusable anywhere a compact place list is needed.
 *
 * [showDelete] enables the delete action (My Places management), and the
 * heart icon reflects the per-user favorite state (offline persistence).
 */
class PlaceAdapter(
    private var places: List<Place> = emptyList(),
    private val showDelete: Boolean,
    private val onPlaceClick: (Place) -> Unit,
    private val onFavoriteClick: (Place) -> Unit,
    private val onDeleteClick: (Place) -> Unit
) : RecyclerView.Adapter<PlaceAdapter.Holder>() {

    class Holder(val binding: ItemPlaceBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemPlaceBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun getItemCount(): Int = places.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val place = places[position]
        with(holder.binding) {
            txtItemName.text = place.name
            txtItemCategory.text = place.category.displayName
            txtItemAddress.text =
                if (place.isEvent && place.eventDate != null) place.eventDate
                else place.address

            val avg = DataRepository.averageRating(place.id)
            val count = DataRepository.reviewCount(place.id)
            if (avg != null) {
                ratingItemSmall.rating = avg
                txtItemRating.text = String.format("%.1f (%d)", avg, count)
            } else {
                ratingItemSmall.rating = 0f
                txtItemRating.text = root.context.getString(R.string.no_rating)
            }

            ImageStore.loadInto(root.context, place.photoSources.firstOrNull(), imgPlaceThumb)

            // Heart reflects the favorite state of the logged-in user.
            val fav = DataRepository.isFavorite(place.id)
            btnItemFavorite.setImageResource(
                if (fav) R.drawable.ic_heart else R.drawable.ic_heart_outline
            )

            btnItemDelete.visibility =
                if (showDelete) View.VISIBLE else View.GONE

            root.setOnClickListener { onPlaceClick(place) }
            btnItemFavorite.setOnClickListener { onFavoriteClick(place) }
            btnItemDelete.setOnClickListener { onDeleteClick(place) }
        }
    }

    /** Replaces the list and refreshes every row. */
    fun submit(newList: List<Place>) {
        places = newList
        notifyDataSetChanged()
    }
}
