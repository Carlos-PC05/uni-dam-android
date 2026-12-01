package com.example.aplicacion.di

import com.example.aplicacion.data.repository.AuthRepository
import com.example.aplicacion.data.repository.FirebaseAuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun proveerAuth(): FirebaseAuth {
        return FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun proveerFirestore(): FirebaseFirestore {
        val firestore = FirebaseFirestore.getInstance()
        // SIN CACHÉ EN DISCO
        firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
        return firestore
    }

    @Provides
    @Singleton
    fun proveerAuthRepository(auth: FirebaseAuth, firestore: FirebaseFirestore): AuthRepository {
        return FirebaseAuthRepository(auth, firestore)
    }
}
