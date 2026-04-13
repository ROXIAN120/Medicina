package com.example.sensordetemperatura.ui.historial

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.sensordetemperatura.Registro
import com.example.sensordetemperatura.RegistroAdapter
import com.example.sensordetemperatura.databinding.FragmentHistorialBinding
import com.google.firebase.database.*
import java.text.SimpleDateFormat
import java.util.*

class HistorialFragment : Fragment() {

    private var _binding: FragmentHistorialBinding? = null
    private val binding get() = _binding!!

    private lateinit var recyclerViewRegistros: RecyclerView
    private lateinit var recyclerViewRegistros2: RecyclerView
    private lateinit var adapterRegistros: RegistroAdapter
    private lateinit var adapterRegistros2: RegistroAdapter
    private val listaRegistros = mutableListOf<Registro>()
    private val listaRegistros2 = mutableListOf<Registro>()
    private lateinit var database: DatabaseReference

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistorialBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Inicializar RecyclerViews
        recyclerViewRegistros = binding.recyclerViewRegistros
        recyclerViewRegistros.layoutManager = LinearLayoutManager(requireContext())
        adapterRegistros = RegistroAdapter(listaRegistros)
        recyclerViewRegistros.adapter = adapterRegistros

        recyclerViewRegistros2 = binding.recyclerViewRegistros2
        recyclerViewRegistros2.layoutManager = LinearLayoutManager(requireContext())
        adapterRegistros2 = RegistroAdapter(listaRegistros2)
        recyclerViewRegistros2.adapter = adapterRegistros2

        // Inicializar Firebase
        database = FirebaseDatabase
            .getInstance("https://medicina-upds-default-rtdb.firebaseio.com/")
            .reference

        // Cargar ambos nodos
        cargarRegistros("registros", listaRegistros, adapterRegistros)
        cargarRegistros("registros2", listaRegistros2, adapterRegistros2)
    }

    private fun cargarRegistros(
        nodo: String,
        lista: MutableList<Registro>,
        adapter: RegistroAdapter
    ) {
        database.child(nodo)
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    lista.clear()
                    snapshot.children.forEach { registroSnapshot ->
                        val humedad = registroSnapshot.child("humedad").getValue(Float::class.java)
                        val temperatura = registroSnapshot.child("temperatura").getValue(Float::class.java)
                        val timestamp = registroSnapshot.child("timestamp").getValue(Long::class.java)

                        if (humedad != null && temperatura != null) {
                            val ts = timestamp ?: obtenerTimestampDesdeNombre(registroSnapshot.key)
                            lista.add(0, Registro(temperatura, humedad, ts))
                        }
                    }
                    adapter.notifyDataSetChanged()
                }

                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun obtenerTimestampDesdeNombre(nombre: String?): Long {
        return try {
            nombre?.let {
                val formato = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault())
                formato.parse(it)?.time ?: 0L
            } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
