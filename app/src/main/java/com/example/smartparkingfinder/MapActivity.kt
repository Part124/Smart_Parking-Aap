package com.example.smartparkingfinder

import android.app.AlertDialog
import android.location.Address
import android.location.Geocoder
import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import java.io.IOException
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class MapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private lateinit var etSearch: EditText
    private lateinit var btnSearch: Button
    private var currentParkingSpots: List<FirebaseManager.ParkingSpot> = emptyList()
    private val markersMap = mutableMapOf<String, Marker>()

    private fun Double.toRadians(): Double = this * PI / 180.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        initializeViews()
        setupMap()
    }

    private fun initializeViews() {
        etSearch = findViewById(R.id.etSearch)
        btnSearch = findViewById(R.id.btnSearch)

        // Fixed keyboard configuration
        etSearch.inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

        etSearch.isSingleLine = true
        etSearch.imeOptions = EditorInfo.IME_ACTION_SEARCH

        etSearch.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN) {
                val location = etSearch.text.toString().trim()
                if (location.isNotEmpty()) searchLocation(location)
                true
            } else false
        }

        btnSearch.setOnClickListener {
            val location = etSearch.text.toString().trim()
            if (location.isNotEmpty()) searchLocation(location)
            else Toast.makeText(this, "Please enter a location", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupMap() {
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap.uiSettings.isZoomControlsEnabled = true

        val bangalore = LatLng(12.9716, 77.5946)
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(bangalore, 13f))
        mMap.setMinZoomPreference(11f)
        mMap.setMaxZoomPreference(18f)

        checkAndLoadData()

        mMap.setOnMapLongClickListener { latLng ->
            handleMapLongClick(latLng)
        }

        mMap.setOnMarkerClickListener { marker ->
            showMarkerRemoveDialog(marker)
            true
        }
    }

    private fun handleMapLongClick(latLng: LatLng) {
        val existingSpot = findParkingSpotAtLocation(latLng)

        if (existingSpot != null) {
            // Show confirmation dialog to permanently delete the parking spot
            showDeleteConfirmationDialog(existingSpot)
        } else {
            // If no spot exists, show dialog to add new one
            showAddParkingDialog(latLng)
        }
    }

    private fun showDeleteConfirmationDialog(spot: FirebaseManager.ParkingSpot) {
        AlertDialog.Builder(this)
            .setTitle("Delete Parking Spot")
            .setMessage("Do you want to permanently delete \"${spot.name}\" parking spot?")
            .setPositiveButton("Delete") { dialog, _ ->
                // Permanently delete from Firebase
                FirebaseManager.removeParkingSpot(spot.id) { success ->
                    if (success) {
                        Toast.makeText(this, "Parking spot permanently deleted", Toast.LENGTH_SHORT).show()
                        checkAndLoadData() // Reload data to reflect changes
                    } else {
                        Toast.makeText(this, "Failed to delete spot", Toast.LENGTH_SHORT).show()
                    }
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun findParkingSpotAtLocation(latLng: LatLng): FirebaseManager.ParkingSpot? {
        val tolerance = 0.001
        return currentParkingSpots.firstOrNull { spot ->
            val spotLatLng = LatLng(spot.latitude, spot.longitude)
            calculateDistance(latLng, spotLatLng) <= tolerance
        }
    }

    private fun removeMarkerFromMap(spotId: String) {
        markersMap[spotId]?.remove()
        markersMap.remove(spotId)
    }

    private fun addMarkerToMap(spot: FirebaseManager.ParkingSpot) {
        val location = LatLng(spot.latitude, spot.longitude)
        val marker = mMap.addMarker(
            MarkerOptions()
                .position(location)
                .title(spot.name)
                .snippet("Status: Available")
        )
        marker?.tag = spot.id
        marker?.let { markersMap[spot.id] = it }
    }

    private fun showAddParkingDialog(latLng: LatLng) {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Add Parking Spot")
        val input = EditText(this)
        input.hint = "Enter parking spot name"
        builder.setView(input)
        builder.setPositiveButton("Add") { dialog, _ ->
            val name = input.text.toString().trim()
            if (name.isNotEmpty()) {
                val id = System.currentTimeMillis().toString()
                val spot = FirebaseManager.ParkingSpot(
                    id = id,
                    name = name,
                    latitude = latLng.latitude,
                    longitude = latLng.longitude,
                    address = "Custom Location",
                    isAvailable = true
                )
                FirebaseManager.addParkingSpot(spot) { success ->
                    if (success) {
                        Toast.makeText(this, "Parking spot added", Toast.LENGTH_SHORT).show()
                        checkAndLoadData()
                    } else {
                        Toast.makeText(this, "Failed to add spot", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                Toast.makeText(this, "Parking spot name cannot be empty", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }
        builder.setNegativeButton("Cancel") { dialog, _ ->
            dialog.dismiss()
        }
        builder.show()
    }

    private fun showMarkerRemoveDialog(marker: Marker) {
        val spotId = marker.tag as? String ?: return
        AlertDialog.Builder(this)
            .setTitle("Mark Spot Unavailable")
            .setMessage("Do you want to mark ${marker.title} as unavailable?")
            .setPositiveButton("Yes") { dialog, _ ->
                FirebaseManager.updateParkingSpotAvailability(spotId, false) { success ->
                    if (success) {
                        removeMarkerFromMap(spotId)
                        Toast.makeText(this, "Parking is now unavailable", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Failed to update spot", Toast.LENGTH_SHORT).show()
                    }
                }
                dialog.dismiss()
            }
            .setNegativeButton("No") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun checkAndLoadData() {
        FirebaseManager.getParkingSpots { spots ->
            currentParkingSpots = spots
            displayParkingSpots(spots)
        }
    }

    private fun displayParkingSpots(spots: List<FirebaseManager.ParkingSpot>) {
        markersMap.values.forEach { it.remove() }
        markersMap.clear()

        // Only show available spots
        spots.filter { it.isAvailable }.forEach { spot ->
            addMarkerToMap(spot)
        }
    }

    private fun searchLocation(locationName: String) {
        val geocoder = Geocoder(this)
        try {
            @Suppress("DEPRECATION")
            val addressList: List<Address>? = geocoder.getFromLocationName(locationName, 1)
            if (!addressList.isNullOrEmpty()) {
                val address = addressList[0]
                val latLng = LatLng(address.latitude, address.longitude)
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
                findNearbyParkingSpots(latLng, locationName)
            } else {
                Toast.makeText(this, "Location not found. Try another.", Toast.LENGTH_LONG).show()
            }
        } catch (e: IOException) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }

    private fun findNearbyParkingSpots(searchLocation: LatLng, locationName: String) {
        FirebaseManager.getParkingSpots { spots ->
            markersMap.values.forEach { it.remove() }
            markersMap.clear()

            val nearbySpots = spots.filter { spot ->
                val loc = LatLng(spot.latitude, spot.longitude)
                calculateDistance(searchLocation, loc) <= 5.0 && spot.isAvailable
            }

            if (nearbySpots.isEmpty()) {
                Toast.makeText(this, "No parking spots near $locationName", Toast.LENGTH_LONG).show()
            } else {
                nearbySpots.forEach { spot ->
                    val loc = LatLng(spot.latitude, spot.longitude)
                    val distance = calculateDistance(searchLocation, loc)
                    val marker = mMap.addMarker(
                        MarkerOptions()
                            .position(loc)
                            .title(spot.name)
                            .snippet("${String.format("%.2f", distance)} km away")
                    )
                    marker?.tag = spot.id
                    marker?.let { markersMap[spot.id] = it }
                }
            }
        }
    }

    private fun calculateDistance(loc1: LatLng, loc2: LatLng): Double {
        val earthRadius = 6371.0
        val dLat = (loc2.latitude - loc1.latitude).toRadians()
        val dLon = (loc2.longitude - loc1.longitude).toRadians()
        val a = sin(dLat / 2).pow(2.0) +
                cos(loc1.latitude.toRadians()) * cos(loc2.latitude.toRadians()) *
                sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }
}