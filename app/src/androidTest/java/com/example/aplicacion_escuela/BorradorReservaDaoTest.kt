package com.example.aplicacion_escuela

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aplicacion_escuela.data.BorradorReserva
import com.example.aplicacion_escuela.data.EspacioReserva
import com.example.aplicacion_escuela.data.ReservasDatabase
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BorradorReservaDaoTest {
    @Test
    fun guardarYBuscar_recuperaLaUltimaVersionTrasCerrarLaBase() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val nombre = "prueba-reservas-${UUID.randomUUID()}.db"
        val borrador = BorradorReserva("docente", espacioId = 2L, actividad = "Ensayo", estadoLocal = "EN_COLA")

        try {
            Room.databaseBuilder(contexto, ReservasDatabase::class.java, nombre).build().conCierre { db ->
                db.borradores().guardar(borrador)
                db.borradores().guardar(borrador.copy(actividad = "Actividad final"))
            }
            Room.databaseBuilder(contexto, ReservasDatabase::class.java, nombre).build().conCierre { db ->
                assertEquals(borrador.copy(actividad = "Actividad final"), db.borradores().buscar("docente"))
                assertNull(db.borradores().buscar("otra-cuenta"))
            }
        } finally {
            contexto.deleteDatabase(nombre)
        }
    }

    @Test
    fun guardarEspacios_reemplazaElCatalogoSoloParaLaCuentaActual() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        Room.inMemoryDatabaseBuilder(contexto, ReservasDatabase::class.java).build().conCierre { db ->
            val dao = db.borradores()
            dao.guardarEspacios("docente", listOf(EspacioReserva(1, "Sala inicial", 10)))
            dao.guardarEspacios("otra", listOf(EspacioReserva(2, "Biblioteca", 12)))
            dao.guardarEspacios("docente", listOf(EspacioReserva(3, "Laboratorio", 20)))

            assertEquals(listOf("Laboratorio"), dao.buscarEspacios("docente").map { it.nombre })
            assertEquals(listOf("Biblioteca"), dao.buscarEspacios("otra").map { it.nombre })
        }
    }

    @Test
    fun eliminar_borraSoloElBorradorDeLaCuenta() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        Room.inMemoryDatabaseBuilder(contexto, ReservasDatabase::class.java).build().conCierre { db ->
            val dao = db.borradores()
            val otro = BorradorReserva("otro", actividad = "Lectura")
            dao.guardar(BorradorReserva("docente"))
            dao.guardar(otro)
            dao.eliminar("docente")
            assertNull(dao.buscar("docente"))
            assertEquals(otro, dao.buscar("otro"))
        }
    }
}


private suspend fun <T> ReservasDatabase.conCierre(accion: suspend (ReservasDatabase) -> T): T {
    try {
        return accion(this)
    } finally {
        close()
    }
}