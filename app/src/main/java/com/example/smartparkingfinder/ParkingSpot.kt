package com.example.smartparkingfinder

data class ParkingSpot(

    val id: String = "",
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val isAvailable: Boolean = true,
    val address: String = ""
) {

        val availableSlots: String = ""

    fun extracted(): String {

                return TODO("Provide the return value")
    }

    // No-argument constructor required by Firebase
    constructor() : this("", "", 0.0, 0.0, true, "")
}