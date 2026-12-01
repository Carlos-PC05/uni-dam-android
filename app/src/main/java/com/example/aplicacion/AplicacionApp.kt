package com.example.aplicacion

import android.app.Application
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AplicacionApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // SIN CACHÉ EN DISCO: antes de cualquier uso de Firestore
        FirebaseFirestore.getInstance().firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }
}
