package com.example.cityguide.ui.map

import androidx.lifecycle.ViewModel
import com.example.cityguide.data.Category
import com.example.cityguide.data.DataRepository
import com.example.cityguide.data.Place

/**
 * ViewModel of the ExploreMapScreen.
 *
 * Holding the filter/selection state here makes the screen rotation-safe:
 * after the device rotates the map is re-attached, but the active category
 * chip, the search query, the selected pin and even the last camera position
 * are restored from this ViewModel, so nothing visually jumps or resets.
 */
class MapViewModel : ViewModel() {

    /** null = "All" chip selected. */
    var selectedCategory: Category? = null

    /** Current text typed in the search bar. */
    var query: String = ""

    /** Place id whose summary card is currently open (null = closed). */
    var selectedPlaceId: String? = null

    /** Last camera target, restored after rotation so the map does not jump. */
    var cameraTarget: com.google.android.gms.maps.model.LatLng? = null

    /** Cached result of the last search (rendered in the dropdown list). */
    var searchResults: List<Place> = emptyList()
        private set

    /**
     * Runs the combined text + category filter over the data store and caches
     * the result. The data set is small (local ArrayList), so this is cheap
     * enough to run synchronously on the main thread.
     */
    fun performSearch(): List<Place> =
        DataRepository.visiblePlaces(selectedCategory, query).also { searchResults = it }
}
