package com.example.cityguide.ui.add

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cityguide.R
import com.example.cityguide.data.Category
import com.example.cityguide.data.DataRepository
import com.example.cityguide.data.Place
import com.example.cityguide.databinding.ActivityAddPlaceBinding
import com.example.cityguide.util.ImageStore
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.UUID

/**
 * Add New Venue / Event screen (AddPlaceScreen).
 *
 * The user picks a location either by tapping the embedded map or with the
 * "Use My Current Location" button (GPS), uploads photographs from the
 * gallery, selects a category chip, writes a description and optionally
 * marks the point as an event with a date. Saving returns RESULT_OK to the
 * Explore map, which then draws the new pin.
 */
class AddPlaceActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddPlaceBinding
    private var map: GoogleMap? = null

    /** Location chosen on the map (null until the user taps / uses GPS). */
    private var selectedLocation: LatLng? = null

    /** URIs of the photos picked from the gallery. */
    private val pickedPhotos = mutableListOf<Uri>()

    /** Date chosen for events (formatted dd.MM.yyyy). */
    private var eventDateText: String? = null

    private val photoPicker =
        registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            pickedPhotos.addAll(uris)
            updatePhotoUi()
        }

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) useMyCurrentLocation()
            else Toast.makeText(
                this, R.string.location_permission_rationale, Toast.LENGTH_LONG
            ).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddPlaceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbarAdd.setNavigationOnClickListener { finish() }

        setupMapPicker()
        setupButtons()
        setupEventSwitch()
    }

    // ------------------------------------------------------------------
    // Map picker
    // ------------------------------------------------------------------

    private fun setupMapPicker() {
        (supportFragmentManager.findFragmentById(R.id.mapPicker) as SupportMapFragment)
            .getMapAsync { googleMap ->
                map = googleMap
                googleMap.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(41.0082, 28.9784), 12f)
                )
                // Every tap on the picker map moves the selection marker.
                googleMap.setOnMapClickListener { latLng ->
                    selectedLocation = latLng
                    googleMap.clear()
                    googleMap.addMarker(
                        MarkerOptions()
                            .position(latLng)
                            .title(getString(R.string.cd_selected_marker))
                    )
                }
            }
    }

    @SuppressLint("MissingPermission")
    private fun useMyCurrentLocation() {
        val client = LocationServices.getFusedLocationProviderClient(this)
        client.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            CancellationTokenSource().token
        ).addOnSuccessListener { location ->
            val latLng = if (location != null) {
                LatLng(location.latitude, location.longitude)
            } else null
            if (latLng != null) {
                selectLocationOnMap(latLng)
            } else {
                Toast.makeText(this, R.string.location_failed, Toast.LENGTH_SHORT).show()
            }
        }.addOnFailureListener {
            Toast.makeText(this, R.string.location_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** Places the marker at [latLng] and animates the camera there. */
    private fun selectLocationOnMap(latLng: LatLng) {
        selectedLocation = latLng
        map?.clear()
        map?.addMarker(
            MarkerOptions()
                .position(latLng)
                .title(getString(R.string.cd_selected_marker))
        )
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
    }

    // ------------------------------------------------------------------
    // Buttons / inputs
    // ------------------------------------------------------------------

    private fun setupButtons() {
        binding.btnAddPhotos.setOnClickListener { photoPicker.launch("image/*") }
        binding.btnUseMyLocation.setOnClickListener {
            if (ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                useMyCurrentLocation()
            } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        binding.btnSavePlace.setOnClickListener { savePlace() }
    }

    private fun updatePhotoUi() {
        binding.photosPreview.layoutManager = LinearLayoutManager(
            this, LinearLayoutManager.HORIZONTAL, false
        )
        binding.photosPreview.adapter = PhotoThumbAdapter(pickedPhotos) { position ->
            pickedPhotos.removeAt(position)
            updatePhotoUi()
        }
        binding.txtPhotosCount.text = getString(R.string.photos_selected, pickedPhotos.size)
    }

    private fun setupEventSwitch() {
        binding.switchEvent.setOnCheckedChangeListener { _, checked ->
            binding.tilEventDate.visibility = if (checked) View.VISIBLE else View.GONE
        }
        binding.etEventDate.setOnClickListener { showDatePicker() }
        binding.tilEventDate.setEndIconOnClickListener { showDatePicker() }
    }

    private fun showDatePicker() {
        val calendar = java.util.Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                eventDateText = String.format("%02d.%02d.%04d", day, month + 1, year)
                binding.etEventDate.setText(eventDateText)
            },
            calendar.get(java.util.Calendar.YEAR),
            calendar.get(java.util.Calendar.MONTH),
            calendar.get(java.util.Calendar.DAY_OF_MONTH)
        ).show()
    }

    // ------------------------------------------------------------------
    // Save
    // ------------------------------------------------------------------

    /** Validates the form and stores the new place in the repository. */
    private fun savePlace() {
        val name = binding.etPlaceName.text?.toString()?.trim().orEmpty()
        val description = binding.etDescription.text?.toString()?.trim().orEmpty()
        val hours = binding.etHours.text?.toString()?.trim().orEmpty()

        var valid = true
        if (name.isEmpty()) {
            binding.tilPlaceName.error = getString(R.string.error_name_required); valid = false
        }
        val category = when (binding.chipGroupCategory.checkedChipId) {
            binding.chipACafe.id -> Category.CAFE
            binding.chipAStudy.id -> Category.STUDY
            binding.chipAConcert.id -> Category.CONCERT
            binding.chipAExhibition.id -> Category.EXHIBITION
            binding.chipARestaurant.id -> Category.RESTAURANT
            binding.chipAPark.id -> Category.PARK
            else -> null
        }
        if (category == null) {
            Toast.makeText(this, R.string.error_category_required, Toast.LENGTH_SHORT).show()
            valid = false
        }
        val location = selectedLocation
        if (location == null) {
            Toast.makeText(this, R.string.error_location_required, Toast.LENGTH_SHORT).show()
            valid = false
        }
        if (!valid || category == null || location == null) return

        // Copy selected photos into app-private storage so they persist.
        val stored = pickedPhotos.mapNotNull { uri ->
            ImageStore.save(this, uri).takeIf { it.isNotEmpty() }
        }
        val photos = stored.ifEmpty { listOf(categoryPhotoPlaceholder(category)) }

        val place = Place(
            id = UUID.randomUUID().toString(),
            name = name,
            description = description,
            category = category,
            latitude = location.latitude,
            longitude = location.longitude,
            address = binding.etAddress.text?.toString()?.trim().orEmpty(),
            openingHours = hours,
            photoSources = photos.toMutableList(),
            addedBy = DataRepository.currentUser?.username ?: "unknown",
            createdAt = System.currentTimeMillis(),
            isEvent = binding.switchEvent.isChecked,
            eventDate = if (binding.switchEvent.isChecked) eventDateText else null
        )
        DataRepository.addPlace(place)

        Toast.makeText(this, R.string.place_saved, Toast.LENGTH_SHORT).show()
        setResult(Activity.RESULT_OK)
        finish()
    }

    /** Bundled illustration used when the user adds a place with no photo. */
    private fun categoryPhotoPlaceholder(category: Category): String = when (category) {
        Category.CAFE -> "photo_cafe"
        Category.STUDY -> "photo_study"
        Category.CONCERT -> "photo_concert"
        Category.EXHIBITION -> "photo_exhibition"
        Category.RESTAURANT -> "photo_restaurant"
        Category.PARK -> "photo_park"
    }
}
