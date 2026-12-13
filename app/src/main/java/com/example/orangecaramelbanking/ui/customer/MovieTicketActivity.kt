package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import com.example.orangecaramelbanking.R

class MovieTicketActivity : GeneralPaymentActivity() {

    override val serviceTitle = "Movie"
    override val serviceDescription = "Buy cinema tickets online"
    override val serviceIconResId = R.drawable.ic_movie
    override val serviceColorResId = R.color.white

    override fun onCreate(savedInstanceState: Bundle?) {
        utilityType = UtilityType.MOVIE_TICKET
        providerName = "Cinema/Theater"
        super.onCreate(savedInstanceState)

        // Customize for movie tickets
        binding.tilOrderId.hint = "Movie/Show Code"
        binding.tilDescription.hint = "Movie details (e.g., Movie name, Showtime)"
    }
}