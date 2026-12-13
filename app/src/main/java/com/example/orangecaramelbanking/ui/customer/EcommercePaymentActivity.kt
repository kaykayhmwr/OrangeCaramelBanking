package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import com.example.orangecaramelbanking.R

class EcommercePaymentActivity : GeneralPaymentActivity() {

    override val serviceTitle = "E-commerce"
    override val serviceDescription = "Pay for products on online stores"
    override val serviceIconResId = R.drawable.ic_ecommerce
    override val serviceColorResId = R.color.white

    override fun onCreate(savedInstanceState: Bundle?) {
        utilityType = UtilityType.ECOMMERCE
        providerName = "E-commerce"
        super.onCreate(savedInstanceState)

        // Customize for e-commerce
        binding.tilOrderId.hint = "Order/Invoice Number"
        binding.tilDescription.hint = "Product details (e.g., Product name, Quantity)"
    }
}