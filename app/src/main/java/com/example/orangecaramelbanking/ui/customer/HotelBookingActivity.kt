package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import com.example.orangecaramelbanking.R

class HotelBookingActivity : GeneralPaymentActivity() {

    override val serviceTitle = "Hotel"
    override val serviceDescription = "Book hotels & accommodations"
    override val serviceIconResId = R.drawable.ic_hotel
    override val serviceColorResId = R.color.white

    override fun onCreate(savedInstanceState: Bundle?) {
        utilityType = UtilityType.HOTEL_BOOKING
        providerName = "Hotel"
        super.onCreate(savedInstanceState)

        // Customize for hotel booking
        binding.tilOrderId.hint = "Booking/Reservation ID"
        binding.tilDescription.hint = "Hotel details (e.g., Hotel name, Room type, Dates)"
    }
}