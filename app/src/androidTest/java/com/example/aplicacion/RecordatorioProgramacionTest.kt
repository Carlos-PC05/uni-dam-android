package com.example.aplicacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import androidx.work.await
import com.example.aplicacion.data.local.RecordatorioProgramacion
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordatorioProgramacionTest {

    @Test
    fun distingueLaHoraDelTrabajoPendienteYLaHoraGuardada() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val uid = UUID.randomUUID().toString()
        val horaGuardada = HoraRecordatorio(20, 0)
        val horaSinGuardar = HoraRecordatorio(21, 0)
        val ahora = ZonedDateTime.now().withHour(22)
        try {
            assertTrue(RecordatorioProgramacion.programar(context, uid, horaSinGuardar, ahora))
            assertTrue(RecordatorioProgramacion.estaProgramado(context, uid, horaSinGuardar))
            assertFalse(RecordatorioProgramacion.estaProgramado(context, uid, horaGuardada))

            assertTrue(RecordatorioProgramacion.programar(context, uid, horaGuardada, ahora))
            assertTrue(RecordatorioProgramacion.estaProgramado(context, uid, horaGuardada))
            assertFalse(RecordatorioProgramacion.estaProgramado(context, uid, horaSinGuardar))
        } finally {
            WorkManager.getInstance(context).cancelUniqueWork("recordatorio-diario-$uid").await()
        }
    }
}
