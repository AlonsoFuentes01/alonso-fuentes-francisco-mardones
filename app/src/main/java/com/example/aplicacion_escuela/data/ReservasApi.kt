package com.example.aplicacion_escuela.data

import java.io.IOException
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class AccesoReserva(
    val token: String,
    val usuario: String,
    val rol: String,
    val nombre: String? = null,
    val fotoBase64: String? = null
)

data class CambioPerfilReserva(val nombre: String, val fotoBase64: String?)
data class PerfilReserva(val nombre: String, val fotoBase64: String?)

data class CambioClaveReserva(val actual: String, val nueva: String)
data class CredencialesReserva(val usuario: String, val clave: String)
data class HorarioReserva(val inicio: String, val termino: String)
data class EspacioReserva(val id: Long, val nombre: String, val capacidad: Int)

data class SolicitudReserva(
    val espacioId: Long,
    val fecha: String,
    val inicio: String,
    val termino: String,
    val actividad: String,
    val grupo: String,
    val participantes: Int
)

data class DetalleReserva(
    val id: Long,
    val espacioId: Long,
    val fecha: String,
    val inicio: String,
    val termino: String,
    val actividad: String,
    val grupo: String,
    val solicitante: String,
    val participantes: Int,
    val estado: String,
    val justificacion: String?
)

data class DecisionReserva(val aceptada: Boolean, val justificacion: String?)

interface SesionesReservaApi {
    @Multipart
    @POST("api/sesiones/registro")
    suspend fun registrar(
        @Part("usuario") usuario: RequestBody,
        @Part("clave") clave: RequestBody,
        @Part documento: MultipartBody.Part,
        @Part("nombre") nombre: RequestBody? = null
    )

    @PATCH("api/sesiones/actual/perfil")
    suspend fun actualizarPerfil(
        @Header("Authorization") token: String,
        @Body datos: CambioPerfilReserva
    ): PerfilReserva

    @POST("api/sesiones/actual/clave")
    suspend fun cambiarClave(
        @Header("Authorization") token: String,
        @Body datos: CambioClaveReserva
    )

    @POST("api/sesiones")
    suspend fun iniciar(@Body datos: CredencialesReserva): AccesoReserva
}

data class TextoQueja(val texto: String)

data class DetalleQueja(
    val reservaId: Long,
    val espacioId: Long,
    val fecha: String,
    val solicitante: String,
    val comentario: String,
    val respuesta: String?,
    val respondida: String?
)

interface ReservasApi {
    @GET("api/reservas/quejas")
    suspend fun quejas(@Header("Authorization") token: String): List<DetalleQueja>

    @POST("api/reservas/{id}/queja")
    suspend fun crearQueja(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: TextoQueja
    ): DetalleQueja

    @POST("api/reservas/{id}/queja/respuesta")
    suspend fun responderQueja(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: TextoQueja
    ): DetalleQueja
    @GET("api/reservas/espacios")
    suspend fun espacios(@Header("Authorization") token: String): List<EspacioReserva>

    @GET("api/reservas/espacios/{id}/ocupados")
    suspend fun ocupados(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Query("fecha") fecha: String
    ): List<HorarioReserva>

    @GET("api/reservas")
    suspend fun consultar(@Header("Authorization") token: String): List<DetalleReserva>

    @POST("api/reservas")
    suspend fun solicitar(
        @Header("Authorization") token: String,
        @Body datos: SolicitudReserva
    ): DetalleReserva

    @POST("api/reservas/{id}/decision")
    suspend fun resolver(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: DecisionReserva
    ): DetalleReserva
}

interface EstadoUsuariosApi {
    @GET("api/sesiones/actual")
    suspend fun comprobar(): Response<Void>
}

class ReservasApiClient(usuariosUrl: String, reservasUrl: String) {
    private val usuarios = cliente(usuariosUrl)
    val estado = usuarios.create(EstadoUsuariosApi::class.java)
    val sesiones = usuarios.create(SesionesReservaApi::class.java)
    val reservas = cliente(reservasUrl).create(ReservasApi::class.java)

    private fun cliente(url: String): Retrofit = Retrofit.Builder()
        .baseUrl(url.trimEnd('/') + "/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
}

fun permiteModoLocal(error: Exception): Boolean =
    error is IOException || (error is HttpException && error.code() in 500..599)

fun mensajeErrorReserva(error: Exception): String = when {
    error is ErrorAcceso -> error.aviso
    error is IOException -> "No hay conexión con el servicio. Vuelve a intentarlo."
    error is HttpException -> when (error.code()) {
        400 -> "Revisa los datos, la capacidad, el horario y la anticipación de un día hábil."
        401 -> "Credenciales inválidas o sesión vencida. Vuelve a iniciar sesión."
        403 -> "Tu perfil no permite esta operación."
        404 -> "El espacio o la reserva ya no está disponible."
        409 -> "El horario se superpone con otra reserva o la solicitud ya fue resuelta."
        else -> "El servicio no está disponible. Vuelve a intentarlo."
    }
    else -> "No fue posible completar la operación."
}