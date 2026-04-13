package com.example.sensordetemperatura

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*

class RegistroAdapter(private val listaRegistros: List<Registro>) :
    RecyclerView.Adapter<RegistroAdapter.RegistroViewHolder>() {

    class RegistroViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvFechaHora: TextView = view.findViewById(R.id.tvFechaHora)
        val tvTemperatura: TextView = view.findViewById(R.id.tvTemperatura)
        val tvHumedad: TextView = view.findViewById(R.id.tvHumedad)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RegistroViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_registro, parent, false)
        return RegistroViewHolder(view)
    }

    override fun onBindViewHolder(holder: RegistroViewHolder, position: Int) {
        val registro = listaRegistros[position]

        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val fechaHora = sdf.format(Date(registro.timestamp))

        holder.tvFechaHora.text = fechaHora
        holder.tvTemperatura.text = "Temperatura: ${registro.temperatura}°C"
        holder.tvHumedad.text = "Humedad: ${registro.humedad}%"
    }

    override fun getItemCount() = listaRegistros.size
}
