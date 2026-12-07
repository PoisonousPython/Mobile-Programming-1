package com.example.cityguide

import android.app.Application
import com.example.cityguide.data.DataRepository

/**
 * Custom [Application] class.
 *
 * The data repository is a process-wide singleton, so the perfect place to
 * initialize it (load persisted data from SharedPreferences and seed the
 * predefined test data on first launch) is here, before any UI is shown.
 */
class CityGuideApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Initialize the in-memory "database" (ArrayLists backed by JSON in
        // SharedPreferences). On the very first launch this also creates the
        // preloaded demo users, venues and events.
        DataRepository.init(this)
    }
}
