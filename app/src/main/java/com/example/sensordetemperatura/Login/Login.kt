package com.example.sensordetemperatura.Login

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.sensordetemperatura.MainActivity_menu
import com.example.sensordetemperatura.R
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        // Verifica si hay sesión activa
        if (auth.currentUser != null) {
            startActivity(Intent(this, MainActivity_menu::class.java))
            finish()
        }

        val correo = findViewById<EditText>(R.id.etCorreo)
        val contraseña = findViewById<EditText>(R.id.etContraseña)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvRecuperar = findViewById<TextView>(R.id.tvRecuperar)


        // Recuperar cuenta enviando un mensaje por whatsapp
        tvRecuperar.setOnClickListener {
            val numero = "+59169706213"
            val mensaje = "Hola, quiero recuperar mi contraseña de la app de temperatura."
            val uri = "https://wa.me/${numero.replace("+", "")}?text=${mensaje.replace(" ", "%20")}"
            val intent = Intent(Intent.ACTION_VIEW)
            intent.data = android.net.Uri.parse(uri)

            try {
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show()
            }
        }


        btnLogin.setOnClickListener {
            val email = correo.text.toString()
            val pass = contraseña.text.toString()

            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Completa todos los campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            auth.signInWithEmailAndPassword(email, pass)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(this, "Inicio de sesión exitoso", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this, MainActivity_menu::class.java))
                        finish()
                    } else {
                        Toast.makeText(this, "Error: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
        }
    }
}
