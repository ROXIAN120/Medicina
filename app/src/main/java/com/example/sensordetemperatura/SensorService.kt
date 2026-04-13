package com.example.sensordetemperatura

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.database.*

class SensorService : Service() {

    private lateinit var database: DatabaseReference
    private var lastNotifiedTemp: Float? = null
    private var currentHumidity: Float = 0f

    override fun onCreate() {
        super.onCreate()
        database = FirebaseDatabase
            .getInstance("https://medicina-upds-default-rtdb.firebaseio.com/")
            .reference

        createChannels()
        startForeground(1, buildForegroundNotification())
        listenSensor()
    }

    private fun createChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    "canal_servicio",
                    "Servicio de Monitoreo",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Servicio en primer plano para monitoreo de sensor" }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    "canal_alerta",
                    "Alertas de Temperatura",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Notificaciones cuando la temperatura supere 8°C o baje de 2°C" }
            )
        }
    }

    private fun buildForegroundNotification(): Notification {
        val intent = Intent(this, MainActivity_menu::class.java)
        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, "canal_servicio")
            .setContentTitle("Monitoreo activo")
            .setContentText("Escuchando temperatura en segundo plano")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pi)
            .build()
    }

    private fun listenSensor() {
        // Actualiza humedad
        database.child("sensor").child("humedad")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(ds: DataSnapshot) {
                    currentHumidity = ds.getValue(Float::class.java) ?: 0f
                }
                override fun onCancelled(e: DatabaseError) {}
            })

        // Escucha temperatura y alerta
        database.child("sensor").child("temperatura")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(ds: DataSnapshot) {
                    val temp = ds.getValue(Float::class.java) ?: return
                    // ✅ SOLO si sube de 8°C o baja de 2°C y es distinto del último alertado
                    if ((temp > 9f || temp < 2f) && temp != lastNotifiedTemp) {
                        lastNotifiedTemp = temp
                        sendAlert(temp, currentHumidity)
                    }
                }
                override fun onCancelled(e: DatabaseError) {}
            })
    }

    private fun sendAlert(temp: Float, hum: Float) {
        val notif = NotificationCompat.Builder(this, "canal_alerta")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Alerta: Temperatura crítica")
            .setContentText("Temp: $temp°C  Hum: $hum%")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        NotificationManagerCompat.from(this).notify(1001, notif)

        // Guardar en registros
        val reg = Registro(
            temperatura = temp,
            humedad = hum,
            timestamp = System.currentTimeMillis()
        )
        database.child("registros").push().setValue(reg)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
