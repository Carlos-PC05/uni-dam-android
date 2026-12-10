package com.example.aplicacion.di

import com.example.aplicacion.data.repository.AuthRepository
import com.example.aplicacion.data.repository.DeudaRepository
import com.example.aplicacion.data.repository.EfectivoRepository
import com.example.aplicacion.data.repository.FirebaseAuthRepository
import com.example.aplicacion.data.repository.FirebaseDeudaRepository
import com.example.aplicacion.data.repository.FirebaseEfectivoRepository
import com.example.aplicacion.data.repository.FirebaseInversionesRepository
import com.example.aplicacion.data.repository.FirebaseMovimientosRepository
import com.example.aplicacion.data.repository.FirebaseSaldoRepository
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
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
    fun proveerFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun proveerFirebaseFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun proveerAuthRepository(auth: FirebaseAuth, firestore: FirebaseFirestore): AuthRepository {
        return FirebaseAuthRepository(auth, firestore)
    }

    @Provides
    @Singleton
    fun proveerSaldoRepository(firestore: FirebaseFirestore): SaldoRepository {
        return FirebaseSaldoRepository(firestore)
    }

    @Provides
    @Singleton
    fun proveerMovimientosRepository(firestore: FirebaseFirestore): MovimientosRepository {
        return FirebaseMovimientosRepository(firestore)
    }

    @Provides
    @Singleton
    fun proveerEfectivoRepository(
        firestore: FirebaseFirestore,
        saldos: SaldoRepository,
        movimientos: MovimientosRepository
    ): EfectivoRepository {
        return FirebaseEfectivoRepository(firestore, saldos, movimientos)
    }

    @Provides
    @Singleton
    fun proveerInversionesRepository(firestore: FirebaseFirestore): InversionesRepository {
        return FirebaseInversionesRepository(firestore)
    }

    @Provides
    @Singleton
    fun proveerDeudaRepository(firestore: FirebaseFirestore): DeudaRepository {
        return FirebaseDeudaRepository(firestore)
    }
}