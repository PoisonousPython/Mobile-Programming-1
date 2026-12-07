package com.example.cityguide.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.cityguide.R
import com.example.cityguide.data.DataRepository
import com.example.cityguide.databinding.ActivityMainBinding
import com.example.cityguide.ui.auth.AuthActivity
import com.example.cityguide.ui.map.ExploreMapFragment
import com.example.cityguide.ui.profile.ProfileFragment
import com.example.cityguide.ui.saved.SavedPlacesFragment

/**
 * Main container activity.
 *
 * Hosts the three top-level screens (ExploreMapFragment, SavedPlacesFragment
 * and ProfileFragment) behind a BottomNavigationView. Fragments are shown and
 * hidden instead of replaced, which keeps the Google Map alive while the user
 * switches tabs. All screen state lives in ViewModels, so device rotation
 * does not reset anything.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Safety net: never show the app content without an open session.
        if (DataRepository.currentUser == null) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Open the default tab only on first creation; after a rotation the
        // FragmentManager restores the previously visible fragments itself.
        if (savedInstanceState == null) {
            openFragment(ExploreMapFragment())
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_map -> { openFragment(findOrAdd<ExploreMapFragment>()); true }
                R.id.nav_saved -> { openFragment(findOrAdd<SavedPlacesFragment>()); true }
                R.id.nav_profile -> { openFragment(findOrAdd<ProfileFragment>()); true }
                else -> false
            }
        }
    }

    /** Generic helper that reuses an existing fragment instance if possible. */
    private inline fun <reified T : Fragment> findOrAdd(): Fragment =
        supportFragmentManager.fragments.firstOrNull { it is T }
            ?: T::class.java.getDeclaredConstructor().newInstance()

    /** Shows [fragment] and hides all others. */
    private fun openFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction().apply {
            supportFragmentManager.fragments.forEach { if (it !== fragment) hide(it) }
            if (fragment.isAdded) show(fragment) else add(R.id.fragmentContainer, fragment)
            commit()
        }
    }
}
