package com.example.aplicacion_escuela

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aplicacion_escuela.data.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RoomAccesoTest {
    @Test fun registroConAdjuntoGrandePersisteTrasReabrirRoom() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val dbNombre = "prueba-acceso-" + UUID.randomUUID()
        val cuenta = CuentaLocal("ana", "Ana", "DOCENTE", byteArrayOf(1), byteArrayOf(2), true)
        val archivo = ByteArray(5 * 1024 * 1024) { (it % 251).toByte() }
        fun abrir() = Room.databaseBuilder(contexto, ReservasDatabase::class.java, dbNombre).build()
        try {
            val primera = abrir()
            try {
                primera.cuentas().registrarPendiente(cuenta, RespaldoRegistro("ana", "respaldo.pdf", archivo))
            } finally { primera.close() }
            val segunda = abrir()
            try {
                val dao = segunda.cuentas()
                assertTrue(dao.buscar("ana")!!.pendiente)
                assertArrayEquals(archivo, dao.respaldo("ana").contenido)
                dao.confirmar(cuenta.copy(pendiente = false))
                assertFalse(dao.buscar("ana")!!.pendiente)
            } finally { segunda.close() }
        } finally { contexto.deleteDatabase(dbNombre) }
    }
}
