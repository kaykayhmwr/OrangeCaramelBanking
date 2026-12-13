package com.example.orangecaramelbanking.ui.maps

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.orangecaramelbanking.databinding.ActivityMapsBinding
import com.example.orangecaramelbanking.R
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions

class MapsActivity : AppCompatActivity(), OnMapReadyCallback, GoogleMap.OnMarkerClickListener {
    private lateinit var binding: ActivityMapsBinding
    private lateinit var googleMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    private var currentLocation: Location? = null
    private var currentMarker: Marker? = null
    private var selectedBranchMarker: Marker? = null

    // Default location: Ton Duc Thang University (District 7)
    private val defaultLocation = LatLng(10.7380, 106.6904)

    // List of Orange Caramel Bank branches
    private val bankBranches = listOf(
        BankBranch("Orange Caramel Banking District 7", 10.7412, 106.6950,
            "123 Nguyen Thi Thap, District 7", "08:00-17:00", "028 3776 1234"),
        BankBranch("Orange Caramel Banking TDTU", 10.7365, 106.6880,
            "19 Nguyen Huu Tho, District 7", "08:00-17:30", "028 3776 1235"),
        BankBranch("Orange Caramel Banking District 5", 10.7555, 106.6633,
            "123 Nguyen Trai, District 5", "08:00-18:00", "028 3776 1239"),
        BankBranch("Orange Caramel Banking District 1", 10.7769, 106.7009,
            "45 Le Loi, District 1", "07:30-17:00", "028 3776 1240"),
        BankBranch("Orange Caramel Banking District 3", 10.7828, 106.6872,
            "78 Hai Ba Trung, District 3", "08:00-17:00", "028 3776 1241")
    )

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1000
        private const val ZOOM_LEVEL = 16f
        private const val LOCATION_UPDATE_INTERVAL = 10000L // 10 seconds
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        setupUI()
        setupMapFragment()
        checkLocationPermission()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnMyLocation.setOnClickListener {
            moveToCurrentLocation()
        }

        binding.btnFindNearest.setOnClickListener {
            findNearestBankBranch()
        }

        binding.btnDirections.setOnClickListener {
            openGoogleMapsForDirections()
        }
    }

    private fun setupMapFragment() {
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.mapView) as? SupportMapFragment
            ?: SupportMapFragment.newInstance().also {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.mapView, it)
                    .commit()
            }
        mapFragment.getMapAsync(this)
    }

    private fun checkLocationPermission() {
        if (!hasLocationPermission()) {
            requestLocationPermission()
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map

        // Enable map controls
        googleMap.uiSettings.isZoomControlsEnabled = true
        googleMap.uiSettings.isMyLocationButtonEnabled = true
        googleMap.uiSettings.isCompassEnabled = true
        googleMap.uiSettings.isMapToolbarEnabled = true

        googleMap.setOnMarkerClickListener(this)

        // Check permission and enable location
        if (hasLocationPermission()) {
            enableMyLocation()
        } else {
            // Show default location if no permission
            showDefaultLocation()
        }

        loadBankBranches()
    }

    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        googleMap.isMyLocationEnabled = true
        startLocationUpdates()
        getCurrentLocation()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_UPDATE_INTERVAL)
            .setMinUpdateIntervalMillis(5000)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.locations.forEach { location ->
                    currentLocation = location
                    updateLocationUI(location)
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )
    }

    @SuppressLint("MissingPermission")
    private fun getCurrentLocation() {
        fusedLocationClient.lastLocation
            .addOnSuccessListener { location: Location? ->
                location?.let {
                    currentLocation = it
                    updateLocationUI(it)
                    Toast.makeText(this, "Found your location!", Toast.LENGTH_SHORT).show()
                } ?: run {
                    // If cannot get location, use default
                    showDefaultLocation()
                    Toast.makeText(this, "Using default location", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { e ->
                showDefaultLocation()
                Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateLocationUI(location: Location) {
        val latLng = LatLng(location.latitude, location.longitude)

        // Clear previous marker
        currentMarker?.remove()

        // Add current location marker
        currentMarker = googleMap.addMarker(
            MarkerOptions()
                .position(latLng)
                .title("Your Location")
                .snippet("Lat: ${location.latitude}, Lng: ${location.longitude}")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE))
        )

        // Update location info text
        binding.tvLocationInfo.text = "Your Location\nLat: ${String.format("%.6f", location.latitude)}, Lng: ${String.format("%.6f", location.longitude)}"

        // Move camera to current location
        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, ZOOM_LEVEL))
    }

    private fun showDefaultLocation() {
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, ZOOM_LEVEL))
        binding.tvLocationInfo.text = "Ton Duc Thang University (Default)\nDistrict 7, HCMC"
    }

    private fun moveToCurrentLocation() {
        if (hasLocationPermission()) {
            currentLocation?.let { location ->
                val latLng = LatLng(location.latitude, location.longitude)
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, ZOOM_LEVEL))
                Toast.makeText(this, "Moved to your location", Toast.LENGTH_SHORT).show()
            } ?: run {
                getCurrentLocation()
            }
        } else {
            requestLocationPermission()
        }
    }

    private fun loadBankBranches() {
        bankBranches.forEach { branch ->
            val branchLatLng = LatLng(branch.latitude, branch.longitude)
            googleMap.addMarker(
                MarkerOptions()
                    .position(branchLatLng)
                    .title(branch.name)
                    .snippet("${branch.address}\n⏰ ${branch.workingHours}\n📞 ${branch.phone}")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
            )?.tag = branch
        }
    }

    private fun findNearestBankBranch() {
        currentLocation ?: run {
            Toast.makeText(this, "Cannot find your location", Toast.LENGTH_SHORT).show()
            return
        }

        val currentLatLng = LatLng(currentLocation!!.latitude, currentLocation!!.longitude)

        // Find nearest branch
        val nearestBranch = bankBranches.minByOrNull { branch ->
            val distance = FloatArray(1)
            Location.distanceBetween(
                currentLatLng.latitude,
                currentLatLng.longitude,
                branch.latitude,
                branch.longitude,
                distance
            )
            distance[0]
        }

        nearestBranch?.let { branch ->
            val branchLatLng = LatLng(branch.latitude, branch.longitude)

            // Calculate distance
            val distance = FloatArray(1)
            Location.distanceBetween(
                currentLatLng.latitude,
                currentLatLng.longitude,
                branch.latitude,
                branch.longitude,
                distance
            )

            val distanceKm = distance[0] / 1000
            val walkTime = (distanceKm * 15).toInt() // Estimated walking time
            val driveTime = (distanceKm * 3).toInt() // Estimated driving time

            // Create bounds to show both locations
            val bounds = LatLngBounds.Builder()
                .include(currentLatLng)
                .include(branchLatLng)
                .build()

            // Animate camera to show both locations
            googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))

            // Draw route
            drawRoute(currentLatLng, branchLatLng)

            // Show info
            Toast.makeText(
                this,
                "NEAREST BRANCH\n" +
                        "${branch.name}\n" +
                        "${branch.address}\n" +
                        "${branch.workingHours}\n" +
                        "${branch.phone}\n" +
                        "Distance: ${String.format("%.1f", distanceKm)}km\n" +
                        "Walk: ~${walkTime} mins\n" +
                        "Drive: ~${driveTime} mins",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openGoogleMapsForDirections() {
        currentLocation?.let { currentLoc ->
            selectedBranchMarker?.tag?.let { tag ->
                if (tag is BankBranch) {
                    // Open Google Maps with directions
                    val uri = String.format(
                        "https://www.google.com/maps/dir/?api=1&origin=%f,%f&destination=%f,%f&travelmode=driving",
                        currentLoc.latitude,
                        currentLoc.longitude,
                        tag.latitude,
                        tag.longitude
                    )

                    Toast.makeText(
                        this,
                        "Opening Google Maps for directions to ${tag.name}",
                        Toast.LENGTH_SHORT
                    ).show()

                    // Note: In real app, you would open an Intent:
                    // val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                    // startActivity(intent)
                } else {
                    Toast.makeText(this, "Please select a bank branch first", Toast.LENGTH_SHORT).show()
                }
            } ?: run {
                Toast.makeText(this, "Please select a bank branch first", Toast.LENGTH_SHORT).show()
            }
        } ?: run {
            Toast.makeText(this, "Cannot get your current location", Toast.LENGTH_SHORT).show()
        }
    }

    private fun drawRoute(start: LatLng, end: LatLng) {
        // Remove previous polylines
        googleMap.clear()

        // Re-add markers
        loadBankBranches()
        currentLocation?.let { updateLocationUI(it) }

        // Draw route line
        val polylineOptions = PolylineOptions()
            .add(start)
            .add(end)
            .width(10f)
            .color(ContextCompat.getColor(this, R.color.primary_color))
            .geodesic(true)

        googleMap.addPolyline(polylineOptions)
    }

    override fun onMarkerClick(marker: Marker): Boolean {
        marker.tag?.let { tag ->
            if (tag is BankBranch) {
                // Highlight selected branch
                selectedBranchMarker?.setIcon(
                    BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                )

                marker.setIcon(
                    BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
                )
                selectedBranchMarker = marker

                // Show info window
                marker.showInfoWindow()

                // Calculate distance if we have current location
                currentLocation?.let { location ->
                    val currentLatLng = LatLng(location.latitude, location.longitude)
                    val distance = FloatArray(1)

                    Location.distanceBetween(
                        currentLatLng.latitude,
                        currentLatLng.longitude,
                        tag.latitude,
                        tag.longitude,
                        distance
                    )

                    val distanceKm = distance[0] / 1000

                    Toast.makeText(
                        this,
                        "${tag.name}\n📏 Distance: ${String.format("%.1f", distanceKm)}km",
                        Toast.LENGTH_SHORT
                    ).show()

                    // Draw route to selected branch
                    drawRoute(currentLatLng, marker.position)
                }

                return true
            }
        }
        return false
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestLocationPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            LOCATION_PERMISSION_REQUEST_CODE
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            LOCATION_PERMISSION_REQUEST_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    // Permission granted, enable location
                    if (::googleMap.isInitialized) {
                        enableMyLocation()
                    }
                } else {
                    Toast.makeText(
                        this,
                        "Location permission denied. Using default location.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::locationCallback.isInitialized) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    data class BankBranch(
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val address: String,
        val workingHours: String,
        val phone: String
    )
}