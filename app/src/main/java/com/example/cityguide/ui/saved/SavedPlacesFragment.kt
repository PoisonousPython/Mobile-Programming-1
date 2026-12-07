package com.example.cityguide.ui.saved

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.example.cityguide.R
import com.example.cityguide.databinding.FragmentSavedBinding
import com.google.android.material.tabs.TabLayoutMediator

/**
 * Saved Places and Profile screen (SavedPlacesScreen).
 *
 * A TabLayout + ViewPager2 pair hosts two tabs:
 *   1. Favorites - favorited venues, stored locally so they are viewable
 *      offline (all data lives on the device, no server needed).
 *   2. My Places - the venues/events the user added themselves, which they
 *      can manage (delete).
 */
class SavedPlacesFragment : Fragment() {

    private var _binding: FragmentSavedBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.pagerSaved.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 2
            override fun createFragment(position: Int): Fragment =
                if (position == 0) SavedListFragment.newInstance(favorites = true)
                else SavedListFragment.newInstance(favorites = false)
        }

        // Connects the TabLayout tabs to the ViewPager2 pages.
        TabLayoutMediator(binding.tabsSaved, binding.pagerSaved) { tab, position ->
            tab.text = getString(
                if (position == 0) R.string.tab_favorites else R.string.tab_my_places
            )
        }.attach()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
