package com.example.aplicacion_escuela

import com.example.aplicacion_escuela.data.*
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AccesoLocalTest {
    private val datos = CredencialesReserva("ana@escuela.cl", "prueba123")
    private val dao = CuentasPrueba()
    private val api = ServicioPrueba()
    private val acceso = AccesoLocal(api, dao)

    @Test
    fun registroPendienteSeConfirmaAlVolverAIngresar() = runBlocking {
        val documento = ByteArray(600_000) { (it % 128).toByte() }
        assertTrue(acceso.registrar(datos.usuario, datos.clave, "respaldo.pdf", documento))
        assertArrayEquals(documento, dao.respaldo(datos.usuario).contenido)

        val local = acceso.iniciar(datos)
        assertTrue(local.pendiente)
        assertNull(local.token)
        assertTrue(
            runCatching { acceso.iniciar(datos.copy(clave = "incorrecta")) }
                .exceptionOrNull() is ErrorAcceso
        )

        api.disponible = true
        assertEquals("token", acceso.iniciar(datos).token)
        assertNull(dao.documento)

        api.disponible = false
        assertFalse(acceso.iniciar(datos).pendiente)
    }

    @Test
    fun iniciarConservaNombreVisibleEnRoomYSigueUsandoElCorreo() = runBlocking {
        api.disponible = true
        api.existe = true
        api.nombreVisible = "Ana"

        val remota = acceso.iniciar(datos)
        assertEquals("Ana", remota.nombreVisible)
        assertEquals(datos.usuario, remota.usuario)

        api.disponible = false
        val local = acceso.iniciar(datos)
        assertEquals("Ana", local.nombreVisible)
        assertEquals(datos.usuario, local.usuario)
        assertNull(local.token)
    }

    @Test
    fun rechazoDelServidorNoAbreUnaSesionLocal() = runBlocking {
        api.disponible = true
        api.existe = true
        acceso.iniciar(datos)

        api.existe = false
        assertTrue(runCatching { acceso.iniciar(datos) }.exceptionOrNull() is HttpException)

        api.disponible = false
        assertTrue(runCatching { acceso.iniciar(datos) }.exceptionOrNull() is ErrorAcceso)
    }

    @Test
    fun actualizarPerfil_guardarNombreYFotoConservaLaIdentidadEnRoom() = runBlocking {
        api.disponible = true
        api.existe = true
        val inicial = acceso.iniciar(datos)

        val actualizado = acceso.actualizarPerfil(inicial, "Ana Pérez", "foto")
        assertEquals(datos.usuario, actualizado.usuario)
        assertEquals("Ana Pérez", actualizado.nombreVisible)
        assertEquals("foto", actualizado.fotoBase64)

        api.disponible = false
        val local = acceso.iniciar(datos)
        assertEquals("Ana Pérez", local.nombreVisible)
        assertEquals("foto", local.fotoBase64)
    }

    private class ServicioPrueba : SesionesReservaApi {
        var disponible = false
        var existe = false
        var nombreVisible: String? = null

        override suspend fun registrar(
            usuario: RequestBody,
            clave: RequestBody,
            documento: MultipartBody.Part,
            nombre: RequestBody?
        ) {
            if (!disponible) throw IOException()
            nombreVisible = nombre?.let { cuerpo ->
                Buffer().also { cuerpo.writeTo(it) }.readUtf8()
            }
            existe = true
        }

        override suspend fun iniciar(datos: CredencialesReserva): AccesoReserva {
            if (!disponible) throw IOException()
            if (!existe) throw HttpException(Response.error<Unit>(401, "".toResponseBody()))
            return AccesoReserva("token", datos.usuario, "DOCENTE", nombreVisible)
        }

        override suspend fun actualizarPerfil(token: String, datos: CambioPerfilReserva): PerfilReserva {
            assertEquals("Bearer token", token)
            nombreVisible = datos.nombre
            return PerfilReserva(datos.nombre, datos.fotoBase64)
        }
        override suspend fun cambiarClave(token: String, datos: CambioClaveReserva) = Unit
    }

    private class CuentasPrueba : CuentasDao {
        var cuenta: CuentaLocal? = null
        var documento: RespaldoRegistro? = null

        override suspend fun buscar(usuario: String) =
            cuenta?.takeIf { it.usuario == usuario }

        override suspend fun insertar(cuenta: CuentaLocal): Long {
            if (this.cuenta != null) return -1
            guardar(cuenta)
            return 1
        }

        override suspend fun guardar(cuenta: CuentaLocal) {
            this.cuenta = cuenta
        }

        override suspend fun adjuntar(respaldo: RespaldoRegistro) {
            documento = respaldo
        }

        override suspend fun quitarRespaldo(usuario: String) {
            documento = null
        }

        override suspend fun nombreArchivo(usuario: String) =
            requireNotNull(documento).archivo

        override suspend fun fragmento(usuario: String, inicio: Int): ByteArray {
            val contenido = requireNotNull(documento).contenido
            return contenido.copyOfRange(inicio - 1, minOf(inicio - 1 + 262144, contenido.size))
        }

        override suspend fun guardarPerfil(usuario: String, nombre: String, foto: String?) {
            cuenta = cuenta?.takeIf { it.usuario == usuario }?.copy(nombre = nombre, fotoBase64 = foto)
        }
        override suspend fun eliminarCoincidencia(usuario: String, verificador: ByteArray): Int {
            if (cuenta?.verificador?.contentEquals(verificador) != true) return 0
            cuenta = null
            return 1
        }
    }
}