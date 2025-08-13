package com.example.simplelocationfirestore

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.location.Location
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.simplelocationfirestore.databinding.ActivityMainBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.firestore.FirebaseFirestore
import androidx.core.graphics.createBitmap

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityMainBinding
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var firestore: FirebaseFirestore
    private lateinit var mMap: GoogleMap

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)

        requestPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)

        binding.btnSaveLocation.setOnClickListener {
            saveLocationToFirestore()
        }
    }

    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(this, "Permission Denied", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveLocationToFirestore() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }

        fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
            if (location != null) {
                val lat = location.latitude
                val lng = location.longitude

                val data = hashMapOf(
                    "latitude" to lat,
                    "longitude" to lng,
                    "timestamp" to System.currentTimeMillis()
                )

                firestore.collection("locations").document("current_location")
                    .set(data)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Location Saved", Toast.LENGTH_SHORT).show()
                        // No need to manually refresh map — listener will update it
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Failed to Save", Toast.LENGTH_SHORT).show()
                    }
            } else {
                Toast.makeText(this, "Location not found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showLocationOnMap(lat: Double, lng: Double) {
        val position = LatLng(lat, lng)
        mMap.clear()

        val marker = MarkerOptions()
            .position(position)
            .title("Saved Location")
            .icon(bitmapFromVector(R.drawable.custom_pin))

        mMap.addMarker(marker)
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(position, 15f))
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        listenToLocationUpdates()
    }

    private fun listenToLocationUpdates() {
        firestore.collection("locations").document("current_location")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("FirestoreListener", "Listen failed", e)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val lat = snapshot.getDouble("latitude") ?: 0.0
                    val lng = snapshot.getDouble("longitude") ?: 0.0
                    Log.d("FirestoreListener", "Location updated: $lat, $lng")
                    showLocationOnMap(lat, lng)
                } else {
                    Log.d("FirestoreListener", "No location data found")
                }
            }
    }

    private fun bitmapFromVector(resourceId: Int): BitmapDescriptor {
        val vectorDrawable = ContextCompat.getDrawable(this, resourceId)!!
        vectorDrawable.setBounds(0, 0, vectorDrawable.intrinsicWidth, vectorDrawable.intrinsicHeight)
        val bitmap = createBitmap(vectorDrawable.intrinsicWidth, vectorDrawable.intrinsicHeight)
        val canvas = Canvas(bitmap)
        vectorDrawable.draw(canvas)
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}
