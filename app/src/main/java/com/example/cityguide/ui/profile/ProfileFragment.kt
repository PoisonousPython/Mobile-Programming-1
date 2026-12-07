package com.example.cityguide.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cityguide.R
import com.example.cityguide.data.DataRepository
import com.example.cityguide.databinding.FragmentProfileBinding
import com.example.cityguide.ui.auth.AuthActivity
import com.example.cityguide.ui.detail.ReviewAdapter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Profile screen (bonus screen beyond the five required ones).
 *
 * Shows the logged-in user's avatar, statistics (places added, reviews
 * written, favorites), a persisted "share my location" preference switch,
 * the list of their recent reviews, and buttons to share the app via an
 * implicit intent and to sign out.
 */
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val user = DataRepository.currentUser ?: return

        // Header: avatar with the first letter of the username.
        binding.txtAvatar.text = user.username.take(1).uppercase(Locale.getDefault())
        binding.txtProfileUsername.text = user.username
        binding.txtMemberSince.text =
            getString(R.string.member_since, dateFormat.format(Date(user.createdAt)))

        // Persisted preference switch.
        binding.switchShareLocation.isChecked = DataRepository.shareLocation
        binding.switchShareLocation.setOnCheckedChangeListener { _, checked ->
            DataRepository.setShareLocation(checked)
        }

        // "Share CityGuide" - implicit ACTION_SEND intent (requirement 11).
        binding.btnShareApp.setOnClickListener {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    getString(R.string.share_app_text, "https://play.google.com/store")
                )
            }
            startActivity(
                Intent.createChooser(sendIntent, getString(R.string.share_app))
            )
        }

        // Sign out: clears the session and returns to the AuthScreen.
        binding.btnSignOut.setOnClickListener {
            DataRepository.logout()
            startActivity(
                Intent(requireContext(), AuthActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        }

        refreshStats()
    }

    /** Recomputes the stat cards and the "my reviews" list. */
    private fun refreshStats() {
        val user = DataRepository.currentUser ?: return
        binding.tvStatPlaces.text = DataRepository.placesByUser(user.username).size.toString()
        binding.tvStatReviews.text = DataRepository.reviewsByUser(user.username).size.toString()
        binding.tvStatFavorites.text = DataRepository.favoritePlaces(user.username).size.toString()

        val myReviews = DataRepository.reviewsByUser(user.username)
        val adapter = ReviewAdapter(myReviews)
        binding.myReviewsList.layoutManager = LinearLayoutManager(requireContext())
        binding.myReviewsList.adapter = adapter
        binding.myReviewsList.isNestedScrollingEnabled = false
        binding.txtNoReviews.visibility =
            if (myReviews.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        refreshStats()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
