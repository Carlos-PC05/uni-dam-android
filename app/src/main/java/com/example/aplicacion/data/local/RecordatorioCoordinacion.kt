package com.example.aplicacion.data.local

import kotlinx.coroutines.sync.Mutex

/**
 * Bloqueo compartido por la publicación del aviso, la programación y la
 * desactivación. Una limpieza no puede colarse entre la comprobación y la
 * publicación, y el worker no puede reactivar un trabajo ya cancelado.
 */
object RecordatorioCoordinacion {
    val mutex = Mutex()
}
