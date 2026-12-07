package com.example.cityguide.ui.detail

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.cityguide.data.Review
import com.example.cityguide.databinding.ItemReviewBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * RecyclerView adapter that renders the list of user reviews shown on
 * PlaceDetailActivity. It is reused on the Profile screen for the
 * "my recent reviews" section.
 */
class ReviewAdapter(
    private var reviews: List<Review> = emptyList()
) : RecyclerView.Adapter<ReviewAdapter.Holder>() {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    class Holder(val binding: ItemReviewBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemReviewBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun getItemCount(): Int = reviews.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val review = reviews[position]
        with(holder.binding) {
            txtReviewerName.text = review.username
            // Circle avatar showing the first letter of the username.
            txtReviewerAvatar.text = review.username.take(1).uppercase(Locale.getDefault())
            ratingReview.rating = review.rating.toFloat()
            txtReviewDate.text = dateFormat.format(Date(review.createdAt))
            txtReviewComment.text = review.comment
        }
    }

    /** Replaces the data set (simple full refresh; lists are small). */
    fun submit(newList: List<Review>) {
        reviews = newList
        notifyDataSetChanged()
    }
}
