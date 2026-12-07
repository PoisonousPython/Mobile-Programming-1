package com.example.cityguide.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cityguide.R
import com.example.cityguide.data.DataRepository
import com.example.cityguide.databinding.ActivityPlaceDetailBinding
import com.google.android.material.snackbar.Snackbar

/**
 * Venue / Event details screen (PlaceDetailScreen).
 *
 * Shows place photographs (ViewPager2 gallery), the average rating, opening
 * hours, the full address, action buttons and the list of user reviews.
 * The user can submit their own 1-5 star review here. The "Get Directions"
 * button launches the external Google Maps application via an implicit
 * intent, and the Share button shares the place with any other app.
 */
class PlaceDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlaceDetailBinding
    private lateinit var placeId: String
    private lateinit var photoAdapter: PhotoPagerAdapter
    private lateinit var reviewAdapter: ReviewAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlaceDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        placeId = intent.getStringExtra(EXTRA_PLACE_ID).orEmpty()
        val place = DataRepository.placeById(placeId)
        if (place == null) {
            finish()
            return
        }

        setupToolbar(place.name)
        setupPhotoGallery(place.photoSources)
        bindPlaceInfo(place.name, place.description, place.openingHours, place.address, place)
        setupActionButtons(place.latitude, place.longitude, place.phone, place.website)
        setupFavoriteButton()
        setupDeleteButton(place.addedBy)
        setupReviewForm()
        setupReviewsList()
        refreshReviews()
    }

    private fun setupToolbar(title: String) {
        binding.toolbar.title = title
        binding.toolbar.setNavigationOnClickListener { finish() }
        // Once the photo gallery collapses, show the title in the toolbar.
        binding.collapsingToolbar.title = " "
    }

    private fun setupPhotoGallery(sources: List<String>) {
        photoAdapter = PhotoPagerAdapter(this, sources)
        binding.photoPager.adapter = photoAdapter
        binding.txtPhotoCount.text = "1 / ${sources.size}"
        binding.photoPager.registerOnPageChangeCallback(object :
            androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.txtPhotoCount.text = "${position + 1} / ${sources.size}"
            }
        })
    }

    private fun bindPlaceInfo(
        name: String, description: String, hours: String, address: String,
        place: com.example.cityguide.data.Place
    ) {
        binding.txtPlaceName.text = name
        binding.txtDescription.text = description
        binding.txtHours.text = hours.ifEmpty { getString(R.string.opening_hours) }
        binding.txtAddress.text = address

        // Event-specific line (only visible for events).
        if (place.isEvent && place.eventDate != null) {
            binding.txtEventDate.visibility = View.VISIBLE
            binding.txtEventDate.text = getString(R.string.event_on, place.eventDate)
        }
    }

    // ------------------------------------------------------------------
    // Action buttons (implicit intents)
    // ------------------------------------------------------------------

    private fun setupActionButtons(
        latitude: Double, longitude: Double, phone: String?, website: String?
    ) {
        // 1) Get Directions -> launches the Google Maps APPLICATION.
        binding.btnDirections.setOnClickListener { openDirections(latitude, longitude) }

        // 2) Share -> implicit ACTION_SEND to any messaging / social app.
        binding.btnShare.setOnClickListener { sharePlace() }

        // 3) Call -> implicit ACTION_DIAL (only when a phone number exists).
        if (phone != null) {
            binding.btnCall.visibility = View.VISIBLE
            binding.btnCall.setOnClickListener {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
            }
        }

        // 4) Website -> implicit ACTION_VIEW on the browser.
        if (website != null) {
            binding.btnWebsite.visibility = View.VISIBLE
            binding.btnWebsite.setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(website)))
            }
        }
    }

    /**
     * Builds an implicit intent for turn-by-turn navigation with the Google
     * Maps app (google.navigation: URI). If the app is missing, falls back to
     * the generic geo: URI, and finally to a browser URL.
     */
    private fun openDirections(latitude: Double, longitude: Double) {
        val mapsAppIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=$latitude,$longitude&mode=d")
        ).setPackage("com.google.android.apps.maps")

        val geoIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude")
        )

        try {
            startActivity(mapsAppIntent)
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(geoIntent)
            } catch (e2: ActivityNotFoundException) {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude")
                    )
                )
            }
        }
    }

    /** Shares place details through an implicit ACTION_SEND chooser. */
    private fun sharePlace() {
        val place = DataRepository.placeById(placeId) ?: return
        val text = getString(
            R.string.share_app_text,
            "${place.name}\n${place.address}\nhttps://maps.google.com/?q=${place.latitude},${place.longitude}"
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_place_title)))
    }

    // ------------------------------------------------------------------
    // Favorites + delete
    // ------------------------------------------------------------------

    private fun setupFavoriteButton() {
        updateFavoriteIcon()
        binding.fabFavorite.setOnClickListener {
            val nowFavorite = DataRepository.toggleFavorite(placeId)
            updateFavoriteIcon()
            Snackbar.make(
                binding.root,
                getString(if (nowFavorite) R.string.favorite_added else R.string.favorite_removed),
                Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    private fun updateFavoriteIcon() {
        val fav = DataRepository.isFavorite(placeId)
        binding.fabFavorite.setImageResource(
            if (fav) R.drawable.ic_heart else R.drawable.ic_heart_outline
        )
    }

    private fun setupDeleteButton(addedBy: String) {
        // Only the contributor can delete their own place.
        val isOwner = DataRepository.currentUser?.username == addedBy
        if (!isOwner) return
        binding.btnDeleteMyPlace.visibility = View.VISIBLE
        binding.btnDeleteMyPlace.setOnClickListener {
            val place = DataRepository.placeById(placeId) ?: return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.delete_place))
                .setMessage(getString(R.string.delete_place_confirm, place.name))
                .setPositiveButton(R.string.delete) { _, _ ->
                    DataRepository.deletePlace(placeId)
                    Toast.makeText(this, R.string.place_deleted, Toast.LENGTH_SHORT).show()
                    finish()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    // ------------------------------------------------------------------
    // Reviews
    // ------------------------------------------------------------------

    private fun setupReviewForm() {
        // Live label under the input RatingBar (1..5 stars).
        binding.ratingInput.setOnRatingBarChangeListener { _, rating, _ ->
            binding.txtRatingLabel.text =
                if (rating.toInt() == 0) getString(R.string.tap_to_rate)
                else getString(R.string.star_label, rating.toInt())
        }
        binding.btnSubmitReview.setOnClickListener { submitReview() }
    }

    private fun submitReview() {
        val rating = binding.ratingInput.rating.toInt()
        if (rating == 0) {
            Toast.makeText(this, R.string.rating_required, Toast.LENGTH_SHORT).show()
            return
        }
        val comment = binding.etReview.text?.toString().orEmpty()
        DataRepository.addOrUpdateReview(placeId, rating, comment)
        binding.etReview.setText("")
        Toast.makeText(this, R.string.review_submitted, Toast.LENGTH_SHORT).show()
        refreshReviews()
    }

    private fun setupReviewsList() {
        reviewAdapter = ReviewAdapter()
        binding.reviewsList.layoutManager = LinearLayoutManager(this)
        binding.reviewsList.adapter = reviewAdapter
        binding.reviewsList.isNestedScrollingEnabled = false
    }

    /** Reloads the review list and updates the average rating display. */
    private fun refreshReviews() {
        val reviews = DataRepository.reviewsFor(placeId)
        reviewAdapter.submit(reviews)

        binding.txtReviewsHeader.text = getString(R.string.reviews_title, reviews.size)
        binding.txtEmptyReviews.visibility =
            if (reviews.isEmpty()) View.VISIBLE else View.GONE

        val avg = DataRepository.averageRating(placeId)
        val count = reviews.size
        if (avg != null) {
            binding.ratingDetail.rating = avg
            binding.txtRatingText.text =
                String.format("%.1f average from %d review(s)", avg, count)
        } else {
            binding.ratingDetail.rating = 0f
            binding.txtRatingText.text = getString(R.string.no_rating)
        }
    }

    companion object {
        private const val EXTRA_PLACE_ID = "extra_place_id"

        /** Convenience factory used by the Explore screen. */
        fun newIntent(context: Context, placeId: String): Intent =
            Intent(context, PlaceDetailActivity::class.java).apply {
                putExtra(EXTRA_PLACE_ID, placeId)
            }
    }
}
