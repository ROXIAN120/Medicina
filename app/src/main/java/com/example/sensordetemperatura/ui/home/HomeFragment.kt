package com.example.sensordetemperatura.ui.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.sensordetemperatura.Registro
import com.example.sensordetemperatura.SensorService
import com.example.sensordetemperatura.databinding.FragmentHomeBinding
import com.google.firebase.database.*
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val database by lazy {
        FirebaseDatabase
            .getInstance("https://medicina-upds-default-rtdb.firebaseio.com/")
            .reference
    }

    private var currentHumidity: Float = 0f
    private var currentTemp: Float = 0f

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return _binding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Iniciar SensorService
        val svcIntent = Intent(requireContext(), SensorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            requireContext().startForegroundService(svcIntent)
        else
            requireContext().startService(svcIntent)

        // Pedir permiso WRITE_EXTERNAL_STORAGE si es necesario
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 1001)
        }

        // Pedir permiso POST_NOTIFICATIONS en Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
        }

        // Crear canal de alertas para SENSOR 1
        crearCanalAlerta()

        // ── SENSOR 1 (CÁMARA) ──
        database.child("sensor").child("temperatura")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val temp = snap.getValue(Float::class.java) ?: return
                    currentTemp = temp
                    binding.tvTemperature2.text = "$temp °C"
                    // Si sale del rango, notificar y registrar
                    if (temp > 9f || temp < 2f) {
                        mostrarNotificacion("Alerta: Temperatura baja", "Actual: $temp °C")
                        val reg = Registro(temp, currentHumidity, System.currentTimeMillis())
                        database.child("registros").push().setValue(reg)
                    }
                }
                override fun onCancelled(err: DatabaseError) {}
            })

        database.child("sensor").child("humedad")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val hum = snap.getValue(Float::class.java) ?: return
                    currentHumidity = hum
                    binding.tvHumidity2.text = "$hum %"
                }
                override fun onCancelled(err: DatabaseError) {}
            })

        binding.btnDescargarReporte2.setOnClickListener {
            exportarRegistrosACSV()
        }

        // ── SENSOR 2 (AMBIENTE) ──
        database.child("sensor2").child("temperatura")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val temp = snap.getValue(Float::class.java) ?: return
                    binding.tvTemperature.text = "$temp °C"
                }
                override fun onCancelled(err: DatabaseError) {}
            })

        database.child("sensor2").child("humedad")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val hum = snap.getValue(Float::class.java) ?: return
                    binding.tvHumidity.text = "$hum %"
                }
                override fun onCancelled(err: DatabaseError) {}
            })

        binding.btnDescargarReporte.setOnClickListener {
            exportarRegistros2ACSV()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // Canal de notificaciones para SENSOR 1
    private fun crearCanalAlerta() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                "canal_alerta",
                "Alertas de Temperatura",
                NotificationManagerCompat.IMPORTANCE_HIGH
            )
            channel.description = "Notificaciones cuando temperatura sale de 2–9 °C"
            val nm = requireContext()
                .getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    // Mostrar notificación para SENSOR 1
    private fun mostrarNotificacion(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val notif = NotificationCompat.Builder(requireContext(), "canal_alerta")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        NotificationManagerCompat.from(requireContext()).notify(1001, notif)
    }

    // Exporta registros de SENSOR 1 (nodo "registros")
    private fun exportarRegistrosACSV() {
        database.child("registros")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val cal = Calendar.getInstance()
                    val porMes = mutableMapOf<String, MutableList<Registro>>()
                    val sdfKey = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault())

                    snap.children.forEach { ch ->
                        val key = ch.key ?: return@forEach
                        val t = ch.child("temperatura").getValue(Float::class.java)
                        val h = ch.child("humedad").getValue(Float::class.java)
                        if (t != null && h != null) {
                            val ts = if (ch.child("timestamp").exists()) {
                                ch.child("timestamp").getValue(Long::class.java)!!
                            } else {
                                sdfKey.parse(key)?.time ?: return@forEach
                            }
                            val reg = Registro(t, h, ts)
                            cal.timeInMillis = ts
                            val mes = cal.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale("es"))!!.lowercase()
                            val year = cal.get(Calendar.YEAR)
                            porMes.getOrPut("${mes}_$year") { mutableListOf() }.add(reg)
                        }
                    }
                    // Agregar lectura actual
                    val ahora = System.currentTimeMillis()
                    porMes.getOrPut(
                        "${cal.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale("es"))!!.lowercase()}_${cal.get(Calendar.YEAR)}"
                    ) { mutableListOf() }
                        .add(Registro(currentTemp, currentHumidity, ahora))

                    guardarCSV(porMes, "_camera")
                }
                override fun onCancelled(err: DatabaseError) {
                    Toast.makeText(requireContext(), "Error al leer registros cámara", Toast.LENGTH_SHORT).show()
                }
            })
    }

    // Exporta registros de SENSOR 2 (nodo "registros2")
    private fun exportarRegistros2ACSV() {
        database.child("registros2")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val cal = Calendar.getInstance()
                    val porMes = mutableMapOf<String, MutableList<Registro>>()
                    val sdfKey = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault())

                    snap.children.forEach { ch ->
                        val key = ch.key ?: return@forEach
                        val t = ch.child("temperatura").getValue(Float::class.java)
                        val h = ch.child("humedad").getValue(Float::class.java)
                        if (t != null && h != null) {
                            val ts = if (ch.child("timestamp").exists()) {
                                ch.child("timestamp").getValue(Long::class.java)!!
                            } else {
                                sdfKey.parse(key)?.time ?: return@forEach
                            }
                            val reg = Registro(t, h, ts)
                            cal.timeInMillis = ts
                            val mes = cal.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale("es"))!!.lowercase()
                            val year = cal.get(Calendar.YEAR)
                            porMes.getOrPut("${mes}_$year") { mutableListOf() }.add(reg)
                        }
                    }

                    guardarCSV(porMes, "_ambient")
                }
                override fun onCancelled(err: DatabaseError) {
                    Toast.makeText(requireContext(), "Error al leer registros ambiente", Toast.LENGTH_SHORT).show()
                }
            })
    }

    // Guarda cada mes en un CSV en Downloads, con sufijo para distinguir
    private fun guardarCSV(porMes: Map<String, List<Registro>>, sufijo: String) {
        val carpeta = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!carpeta.exists()) carpeta.mkdirs()

        porMes.forEach { (mesClave, regs) ->
            try {
                val file = File(carpeta, "${mesClave}${sufijo}.csv")
                if (file.exists()) file.delete()
                val wr = FileWriter(file)
                val sdfF = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val sdfH = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                val cal = Calendar.getInstance()

                // Último día del mes
                cal.timeInMillis = regs.first().timestamp
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

                // Agrupar por semana
                val weeks = regs.groupBy { r ->
                    cal.timeInMillis = r.timestamp
                    ((cal.get(Calendar.DAY_OF_MONTH) - 1) / 7) + 1
                }

                weeks.keys.sorted().forEach { wk ->
                    val start = (wk - 1) * 7 + 1
                    val end = minOf(start + 6, lastDay)
                    wr.append("Semana $wk ($start-$end)\n")
                    wr.append("Fecha,Hora,Temperatura,Humedad\n")
                    weeks[wk]!!
                        .sortedBy { it.timestamp }
                        .forEach { r ->
                            wr.append(
                                "${sdfF.format(Date(r.timestamp))}," +
                                        "${sdfH.format(Date(r.timestamp))}," +
                                        "${r.temperatura}," +
                                        "${r.humedad}\n"
                            )
                        }
                    wr.append("\n")
                }

                wr.flush()
                wr.close()
                Toast.makeText(requireContext(), "CSV guardado: ${file.absolutePath}", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error guardando CSV: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
