package com.example.sensordetemperatura

data class Registro(
    val temperatura: Float = 0f,
    val humedad: Float = 0f,
    val timestamp: Long = 0L
)
