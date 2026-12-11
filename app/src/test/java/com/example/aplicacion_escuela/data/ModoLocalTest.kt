package com.example.aplicacion_escuela.data

import java.io.IOException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ModoLocalTest {
    @Test
    fun permiteModoLocal_aceptaFallasDeRedYDelServicio() {
        assertTrue(permiteModoLocal(IOException()))
        assertTrue(permiteModoLocal(HttpException(Response.error<Unit>(503, "".toResponseBody()))))
    }

    @Test
    fun permiteModoLocal_noOcultaErroresDeCredencialesNiConflictos() {
        for (codigo in listOf(400, 401, 403, 409)) {
            assertFalse(permiteModoLocal(HttpException(Response.error<Unit>(codigo, "".toResponseBody()))))
        }
    }
}
