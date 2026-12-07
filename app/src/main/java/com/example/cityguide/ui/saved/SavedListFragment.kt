package com.example.cityguide.ui.saved

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cityguide.R
import com.example.cityguide.data.DataRepository
import com.example.cityguide.data.Place
import com.example.cityguide.databinding.FragmentSavedListBinding
import com.example.cityguide.ui.detail.PlaceDetailActivity

/**
 * Generic list fragment used for BOTH tabs of the SavedPlacesScreen:
 *  - favorites mode: shows the user's favorited places (viewable offline),
 *  - my places mode: shows places the user added and lets them manage
 *    (delete) them.
 */
class SavedListFragment : Fragment() {

    private var _binding: FragmentSavedListBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: PlaceAdapter

    /** true = favorites tab, false = my places tab. */
    private val favoritesMode: Boolean
        get() = arguments?.getBoolean(ARG_FAVORITES) ?: true

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavedListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = PlaceAdapter(
            showDelete = !favoritesMode,
            onPlaceClick = { place ->
                startActivity(PlaceDetailActivity.newIntent(requireContext(), place.id))
            },
            onFavoriteClick = { place ->
                DataRepository.toggleFavorite(place.id)
                load() // refresh heart states
            },
            onDeleteClick = { place -> confirmDelete(place) }
        )
        binding.listPlaces.layoutManager = LinearLayoutManager(requireContext())
        binding.listPlaces.adapter = adapter

        binding.txtEmpty.text = getString(
            if (favoritesMode) R.string.empty_favorites else R.string.empty_my_places
        )
        load()
    }

    override fun onResume() {
        super.onResume()
        load() // data may have changed while the detail screen was open
    }

    private fun load() {
        val username = DataRepository.currentUser?.username ?: return
        val list = if (favoritesMode) DataRepository.favoritePlaces(username)
        else DataRepository.placesByUser(username)
        adapter.submit(list)
        binding.emptyState.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun confirmDelete(place: Place) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.delete_place))
            .setMessage(getString(R.string.delete_place_confirm, place.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                DataRepository.deletePlace(place.id)
                load()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_FAVORITES = "arg_favorites"

        /** Factory that configures the fragment for one of the two tabs. */
        fun newInstance(favorites: Boolean): SavedListFragment =
            SavedListFragment().apply {
                arguments = Bundle().apply { putBoolean(ARG_FAVORITES, favorites) }
            }
    }
}
