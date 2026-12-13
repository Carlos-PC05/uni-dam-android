package com.example.aplicacion

import android.app.Application
import com.example.aplicacion.data.local.RecordatorioNotificacion
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AplicacionApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // El canal debe existir antes de que WorkManager publique el aviso
        RecordatorioNotificacion.crearCanal(this)
        // SIN CACHÉ EN DISCO: antes de cualquier uso de Firestore
        FirebaseFirestore.getInstance().firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }
}
