package com.example.cityguide.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.cityguide.R
import com.example.cityguide.data.Category
import com.example.cityguide.data.DataRepository
import com.example.cityguide.data.Place
import com.example.cityguide.databinding.FragmentExploreMapBinding
import com.example.cityguide.ui.add.AddPlaceActivity
import com.example.cityguide.ui.detail.PlaceDetailActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource

/**
 * Explore - Map View (ExploreMapScreen): the main screen of the app.
 *
 * Features:
 *  - Centers the map on the user's current GPS location (FusedLocationProvider).
 *  - Shows nearby venues and events as pins, with a different pin color per
 *    category (cafe / study / concert / exhibition / restaurant / park).
 *  - Category filter chips + live search bar at the top.
 *  - Summary information card at the bottom for the selected pin.
 *  - FABs: "+" opens the AddPlaceScreen, the pin FAB re-centers on the user.
 */
class ExploreMapFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentExploreMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapViewModel by activityViewModels()
    private var map: GoogleMap? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var searchAdapter: SearchResultAdapter

    /** Markers by place id, so search results can highlight markers. */
    private val markersById = HashMap<String, Marker>()

    /** Default location (Istanbul center) used until a GPS fix arrives. */
    private val defaultLocation = LatLng(41.0082, 28.9784)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                enableMyLocationAndCenter()
            } else {
                Toast.makeText(
                    requireContext(), R.string.location_permission_rationale,
                    Toast.LENGTH_LONG
                ).show()
                moveTo(defaultLocation)
            }
        }

    private val addPlaceLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            // A new place was added: redraw all pins.
            if (result.resultCode == Activity.RESULT_OK) refreshMarkers()
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExploreMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(requireActivity())

        setupSearch()
        setupChips()
        setupFabs()

        // Obtain the SupportMapFragment and get notified when the map is ready.
        (childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment)
            .getMapAsync(this)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap
        googleMap.uiSettings.isZoomControlsEnabled = true
        googleMap.uiSettings.isCompassEnabled = true
        // We provide our own "locate me" FAB, so hide the default one.
        googleMap.uiSettings.isMyLocationButtonEnabled = false

        googleMap.setOnMarkerClickListener { marker ->
            (marker.tag as? String)?.let { selectPlace(it) }
            true
        }
        // Tapping empty map closes the summary card.
        googleMap.setOnMapClickListener {
            hideSummaryCard()
            binding.cardResults.visibility = View.GONE
        }
        // Remember the camera position so it can be restored after rotation.
        googleMap.setOnCameraIdleListener {
            viewModel.cameraTarget = googleMap.cameraPosition?.target
        }

        // Restore camera position from the ViewModel (rotation support).
        viewModel.cameraTarget?.let {
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(it, 14f))
        }

        // Location permission is requested at runtime (API 23+ requirement).
        if (hasLocationPermission()) {
            enableMyLocationAndCenter()
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        refreshMarkers()

        // Restore the previously selected pin's summary card (rotation).
        viewModel.selectedPlaceId?.let { selectPlace(it) }
    }

    override fun onResume() {
        super.onResume()
        // Data may have changed (new place added, review submitted).
        refreshMarkers()
        viewModel.selectedPlaceId?.let { selectPlace(it) }
    }

    // ------------------------------------------------------------------
    // Markers
    // ------------------------------------------------------------------

    /** Redraws all pins according to the active category chip + search text. */
    private fun refreshMarkers() {
        val googleMap = map ?: return
        googleMap.clear()
        markersById.clear()

        val query = binding.searchView.query?.toString().orEmpty()
        val visible = DataRepository.visiblePlaces(viewModel.selectedCategory, query)
        for (place in visible) {
            val marker = googleMap.addMarker(
                MarkerOptions()
                    .position(LatLng(place.latitude, place.longitude))
                    .title(place.name)
                    .snippet(place.category.displayName)
                    // Different pin color per category (requirement 3.2).
                    .icon(BitmapDescriptorFactory.defaultMarker(place.category.markerHue))
            )
            marker?.tag = place.id
            if (marker != null) markersById[place.id] = marker
        }
    }

    // ------------------------------------------------------------------
    // Summary card
    // ------------------------------------------------------------------

    /** Shows the bottom summary card for the given place. */
    private fun selectPlace(placeId: String) {
        val place = DataRepository.placeById(placeId) ?: return
        viewModel.selectedPlaceId = placeId

        binding.cardSummary.visibility = View.VISIBLE
        binding.txtSummaryName.text = place.name
        binding.txtSummaryCategory.text = place.category.displayName
        binding.txtSummaryDesc.text = place.description
        binding.txtSummaryEvent.visibility =
            if (place.isEvent && place.eventDate != null) View.VISIBLE else View.GONE
        binding.txtSummaryEvent.text = getString(R.string.event_on, place.eventDate.orEmpty())

        val avg = DataRepository.averageRating(placeId)
        val count = DataRepository.reviewCount(placeId)
        if (avg != null) {
            binding.ratingSummarySmall.rating = avg
            binding.txtSummaryRating.text = String.format("%.1f (%d)", avg, count)
        } else {
            binding.ratingSummarySmall.rating = 0f
            binding.txtSummaryRating.text = getString(R.string.no_rating)
        }

        binding.btnViewDetails.setOnClickListener {
            startActivity(PlaceDetailActivity.newIntent(requireContext(), place.id))
        }
    }

    private fun hideSummaryCard() {
        binding.cardSummary.visibility = View.GONE
        viewModel.selectedPlaceId = null
    }

    // ------------------------------------------------------------------
    // Search bar + chips + FABs
    // ------------------------------------------------------------------

    private fun setupSearch() {
        searchAdapter = SearchResultAdapter { place ->
            binding.cardResults.visibility = View.GONE
            val marker = markersById[place.id]
            if (marker != null) {
                marker.showInfoWindow()
            }
            moveTo(LatLng(place.latitude, place.longitude), 16f)
            selectPlace(place.id)
        }
        binding.resultsList.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(
            requireContext()
        )
        binding.resultsList.adapter = searchAdapter

        binding.searchView.setOnQueryTextListener(object :
            androidx.appcompat.widget.SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                updateSearchResults()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.query = newText.orEmpty()
                updateSearchResults()
                return true
            }
        })
    }

    /** Filters the pins and refreshes the results dropdown. */
    private fun updateSearchResults() {
        refreshMarkers()
        val results = viewModel.performSearch()
        searchAdapter.submit(results)
        if (viewModel.query.isBlank()) {
            binding.cardResults.visibility = View.GONE
        } else {
            binding.cardResults.visibility = View.VISIBLE
            binding.txtNoResults.visibility =
                if (results.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun setupChips() {
        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            viewModel.selectedCategory = categoryFor(checkedIds.firstOrNull())
            updateSearchResults()
        }
    }

    /** Maps a chip view id to the matching [Category] (null = All). */
    private fun categoryFor(chipId: Int?): Category? = when (chipId) {
        binding.chipCafe.id -> Category.CAFE
        binding.chipStudy.id -> Category.STUDY
        binding.chipConcert.id -> Category.CONCERT
        binding.chipExhibition.id -> Category.EXHIBITION
        binding.chipRestaurant.id -> Category.RESTAURANT
        binding.chipPark.id -> Category.PARK
        else -> null
    }

    private fun setupFabs() {
        binding.fabAdd.setOnClickListener {
            addPlaceLauncher.launch(Intent(requireContext(), AddPlaceActivity::class.java))
        }
        binding.fabLocate.setOnClickListener {
            if (hasLocationPermission()) centerOnUser() else
                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // ------------------------------------------------------------------
    // GPS location
    // ------------------------------------------------------------------

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun enableMyLocationAndCenter() {
        // Shows the blue "my location" dot on the map.
        map?.isMyLocationEnabled = true
        centerOnUser()
    }

    /** Reads the current GPS fix (with fallbacks) and animates the camera. */
    @SuppressLint("MissingPermission")
    private fun centerOnUser() {
        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            CancellationTokenSource().token
        ).addOnSuccessListener { location ->
            if (location != null) {
                moveTo(LatLng(location.latitude, location.longitude))
            } else {
                fusedLocationClient.lastLocation.addOnSuccessListener { last ->
                    if (last != null) moveTo(LatLng(last.latitude, last.longitude))
                    else {
                        Toast.makeText(
                            requireContext(), R.string.location_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                        moveTo(defaultLocation)
                    }
                }
            }
        }.addOnFailureListener {
            Toast.makeText(requireContext(), R.string.location_failed, Toast.LENGTH_SHORT).show()
            moveTo(defaultLocation)
        }
    }

    private fun moveTo(target: LatLng, zoom: Float = 14f) {
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(target, zoom))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /** Kept for the detail screen navigation helpers. */
        fun placeSummaryIntentSource(place: Place): String = place.name
    }
}
