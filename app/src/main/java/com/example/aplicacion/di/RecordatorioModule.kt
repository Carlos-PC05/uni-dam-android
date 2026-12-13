package com.example.aplicacion.di

import com.example.aplicacion.data.repository.AndroidRecordatorioRepository
import com.example.aplicacion.data.repository.RecordatorioRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RecordatorioModule {

    @Binds
    @Singleton
    abstract fun proveerRecordatorioRepository(
        repositorio: AndroidRecordatorioRepository
    ): RecordatorioRepository
}
