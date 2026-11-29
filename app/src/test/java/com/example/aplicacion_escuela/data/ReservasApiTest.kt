package com.example.aplicacion_escuela.data

import java.io.IOException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ReservasApiTest {
    @Test
    fun explicaElErrorDeConexion() {
        assertTrue(mensajeErrorReserva(IOException()).contains("conexión"))
    }

    @Test
    fun explicaElConflictoYElAccesoDenegado() {
        fun fallo(codigo: Int) = HttpException(Response.error<Unit>(codigo, "".toResponseBody()))
        assertTrue(mensajeErrorReserva(fallo(409)).contains("superpone"))
        assertTrue(mensajeErrorReserva(fallo(403)).contains("perfil"))
    }
}
