package com.example.aplicacion_escuela.data

import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

data class SesionApp(
    val usuario: String,
    val rol: String,
    val token: String?,
    val pendiente: Boolean = false,
    val identificador: String = usuario,
    val nombreVisible: String = usuario.substringBefore('@'),
    val fotoBase64: String? = null
)

class ErrorAcceso(val aviso: String) : Exception(aviso)

private fun derivar(clave: String, sal: ByteArray): ByteArray {
    val spec = PBEKeySpec(clave.toCharArray(), sal, 600_000, 256)
    return try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
}

private fun sinServicio(error: Exception) = error !is SSLException &&
        (error is IOException || (error is HttpException && error.code() in 500..599))

class AccesoLocal(private val api: SesionesReservaApi, private val dao: CuentasDao) {
    private suspend fun cuenta(
        usuario: String,
        nombre: String,
        rol: String,
        clave: String,
        pendiente: Boolean,
        fotoBase64: String? = null
    ) = withContext(Dispatchers.Default) {
        val sal = ByteArray(16).also { SecureRandom().nextBytes(it) }
        CuentaLocal(usuario.lowercase(Locale.ROOT), nombre, rol, sal, derivar(clave, sal), pendiente, fotoBase64)
    }

    private suspend fun coincide(cuenta: CuentaLocal?, clave: String) =
        cuenta != null && withContext(Dispatchers.Default) {
            MessageDigest.isEqual(cuenta.verificador, derivar(clave, cuenta.sal))
        }

    private suspend fun enviar(
        usuario: String,
        clave: String,
        respaldo: RespaldoRegistro,
        nombre: String?
    ) {
        val texto = "text/plain".toMediaType()
        val parte = MultipartBody.Part.createFormData(
            "documento",
            respaldo.archivo,
            respaldo.contenido.toRequestBody("application/octet-stream".toMediaType())
        )

        api.registrar(
            usuario.toRequestBody(texto),
            clave.toRequestBody(texto),
            parte,
            nombre?.toRequestBody(texto)
        )
    }

    // Devuelve true cuando el alta debe confirmarse más adelante con Render.
    suspend fun registrar(
        usuario: String,
        clave: String,
        archivo: String,
        bytes: ByteArray,
        nombre: String? = null
    ): Boolean {
        val id = usuario.trim().lowercase(Locale.ROOT)
        val nombreVisible = nombre?.trim()

        require(nombreVisible == null || nombreVisible.length in 1..80) {
            "El nombre debe tener entre 1 y 80 caracteres."
        }

        val respaldo = RespaldoRegistro(id, archivo, bytes)
        try {
            enviar(id, clave, respaldo, nombreVisible)
        } catch (error: Exception) {
            if (!sinServicio(error)) throw error
            require(Regex("[a-z0-9._-]{1,64}@escuela\\.cl").matches(id) && clave.length in 6..128) {
                "Ingresa un correo @escuela.cl y una contraseña de 6 a 128 caracteres."
            }
            dao.registrarPendiente(
                cuenta(id, nombreVisible ?: id, "DOCENTE", clave, true),
                respaldo
            )
            return true
        }

        dao.confirmar(cuenta(id, nombreVisible ?: id, "DOCENTE", clave, false))
        return false
    }

    suspend fun iniciar(datos: CredencialesReserva): SesionApp {
        val id = datos.usuario.trim().lowercase(Locale.ROOT)
        val local = dao.buscar(id)
        val remoto = try {
            api.iniciar(datos)
        } catch (error: Exception) {
            if (sinServicio(error)) return sesionLocal(local, datos.clave)
            if (error !is HttpException ||
                error.code() !in listOf(401, 403) ||
                !coincide(local, datos.clave)
            ) throw error

            val conocida = requireNotNull(local)
            if (!conocida.pendiente || error.code() == 403) {
                dao.descartar(conocida)
                throw error
            }

            val respaldo = dao.respaldo(id)
            val nombrePendiente = conocida.nombre.takeIf {
                it.isNotBlank() && it != conocida.usuario
            }

            try {
                enviar(id, datos.clave, respaldo, nombrePendiente)
            } catch (alta: Exception) {
                if (sinServicio(alta)) return sesionLocal(conocida, datos.clave)
                if (alta is HttpException && alta.code() in listOf(400, 403, 409, 413, 422)) {
                    dao.descartar(conocida)
                    throw ErrorAcceso(
                        if (alta.code() == 409) {
                            "El correo ya existe en Render. Usa las credenciales de esa cuenta."
                        } else {
                            "Render rechazó el registro pendiente. Revisa los datos y el respaldo y vuelve a registrarte."
                        }
                    )
                }
                throw alta
            }

            try {
                api.iniciar(datos)
            } catch (reintento: Exception) {
                if (sinServicio(reintento)) return sesionLocal(conocida, datos.clave)
                throw reintento
            }
        }

        require(remoto.token.isNotBlank() && remoto.usuario.isNotBlank() && remoto.rol.isNotBlank())

        val nombre = remoto.nombre?.trim()?.takeIf { it.isNotEmpty() }
            ?: local?.nombre?.takeIf { it.isNotBlank() && it != id }
            ?: remoto.usuario.substringBefore('@')

        dao.confirmar(cuenta(id, nombre, remoto.rol, datos.clave, false, remoto.fotoBase64))

        return SesionApp(
            usuario = remoto.usuario,
            rol = remoto.rol,
            token = remoto.token,
            identificador = id,
            nombreVisible = nombre,
            fotoBase64 = remoto.fotoBase64
        )
    }

    private suspend fun sesionLocal(local: CuentaLocal?, clave: String): SesionApp {
        if (local == null) {
            throw ErrorAcceso("Render no está disponible y esta cuenta aún no está guardada en este dispositivo.")
        }
        if (!coincide(local, clave)) {
            throw ErrorAcceso("La contraseña no coincide con la guardada en este dispositivo.")
        }

        val nombre = local.nombre.takeIf { it.isNotBlank() && it != local.usuario }
            ?: local.usuario.substringBefore('@')

        return SesionApp(
            usuario = local.usuario,
            rol = local.rol,
            token = null,
            pendiente = local.pendiente,
            identificador = local.usuario,
            nombreVisible = nombre,
            fotoBase64 = local.fotoBase64
        )
    }

    suspend fun actualizarPerfil(sesion: SesionApp, nombre: String, fotoBase64: String?): SesionApp {
        val token = sesion.token ?: throw ErrorAcceso("Conéctate e inicia sesión para guardar el perfil.")
        val perfil = api.actualizarPerfil("Bearer " + token, CambioPerfilReserva(nombre.trim(), fotoBase64))
        dao.guardarPerfil(sesion.identificador, perfil.nombre, perfil.fotoBase64)
        return sesion.copy(nombreVisible = perfil.nombre, fotoBase64 = perfil.fotoBase64)
    }

    suspend fun cambiarClave(sesion: SesionApp, actual: String, nueva: String) {
        val token = sesion.token ?: throw ErrorAcceso("Inicia sesión con Render para cambiar la contraseña.")
        api.cambiarClave("Bearer " + token, CambioClaveReserva(actual, nueva))
        dao.confirmar(cuenta(sesion.identificador, sesion.nombreVisible, sesion.rol, nueva, false, sesion.fotoBase64))
    }
}