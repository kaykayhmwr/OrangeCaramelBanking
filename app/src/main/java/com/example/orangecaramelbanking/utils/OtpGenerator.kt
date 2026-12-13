package com.example.orangecaramelbanking.utils

import java.security.SecureRandom
import java.util.*

object OtpGenerator {

    private val random = SecureRandom()
    public const val OTP_LENGTH = 6

    fun generateOtp(): String {
        val otp = StringBuilder()

        for (i in 0 until OTP_LENGTH) {
            otp.append(random.nextInt(10)) // 0-9
        }

        return otp.toString()
    }

    fun generateAlphanumericOtp(): String {
        val chars = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val otp = StringBuilder()

        for (i in 0 until OTP_LENGTH) {
            otp.append(chars[random.nextInt(chars.length)])
        }

        return otp.toString()
    }
}