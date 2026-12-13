package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import com.example.orangecaramelbanking.R

class FlightTicketActivity : GeneralPaymentActivity() {

    override val serviceTitle = "Flight"
    override val serviceDescription = "Book domestic & international flights"
    override val serviceIconResId = R.drawable.ic_flight
    override val serviceColorResId = R.color.white

    override fun onCreate(savedInstanceState: Bundle?) {
        utilityType = UtilityType.FLIGHT_TICKET
        providerName = "Airlines Booking"
        super.onCreate(savedInstanceState)

        // Customize for flight tickets
        binding.tilOrderId.hint = "Flight/Booking Number"
        binding.tilDescription.hint = "Flight details (e.g., HAN-SGN, Economy)"
    }
}