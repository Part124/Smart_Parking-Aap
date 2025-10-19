package com.example.smartparkingfinder

import com.google.firebase.database.FirebaseDatabase

object FirebaseManager {
    private val databaseReference = FirebaseDatabase.getInstance().getReference("parking_spots")

    data class ParkingSpot(
        val id: String = "",
        val name: String = "",
        val latitude: Double = 0.0,
        val longitude: Double = 0.0,
        val address: String = "",
        val isAvailable: Boolean = true
    )

    fun getParkingSpots(callback: (List<ParkingSpot>) -> Unit) {
        databaseReference.get().addOnSuccessListener { snapshot ->
            val spots = mutableListOf<ParkingSpot>()
            for (child in snapshot.children) {
                val spot = child.getValue(ParkingSpot::class.java)
                if (spot != null) {
                    spots.add(spot)
                }
            }
            callback(spots)
        }.addOnFailureListener {
            it.printStackTrace()
            callback(emptyList())
        }
    }

    fun addParkingSpot(spot: ParkingSpot, onComplete: (Boolean) -> Unit) {
        databaseReference.child(spot.id).setValue(spot)
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener {
                it.printStackTrace()
                onComplete(false)
            }
    }

    fun removeParkingSpot(spotId: String, onComplete: (Boolean) -> Unit) {
        databaseReference.child(spotId).removeValue()
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener {
                it.printStackTrace()
                onComplete(false)
            }
    }

    // Alias for removeParkingSpot for consistency
    fun deleteParkingSpot(spotId: String, onComplete: (Boolean) -> Unit) {
        removeParkingSpot(spotId, onComplete)
    }

    fun updateParkingSpotAvailability(spotId: String, isAvailable: Boolean, onComplete: (Boolean) -> Unit) {
        val updates = mapOf<String, Any>("isAvailable" to isAvailable)
        databaseReference.child(spotId).updateChildren(updates)
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener {
                it.printStackTrace()
                onComplete(false)
            }
    }
}