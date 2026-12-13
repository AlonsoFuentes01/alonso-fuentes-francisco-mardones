package com.example.aplicacion_escuela.data

import androidx.room.*
import java.io.ByteArrayOutputStream

@Entity(tableName = "cuentas_locales")
data class CuentaLocal(
    @PrimaryKey val usuario: String,
    val nombre: String,
    val rol: String,
    val sal: ByteArray,
    val verificador: ByteArray,
    val pendiente: Boolean,
    val fotoBase64: String? = null
)

@Entity(tableName = "respaldos_registro")
data class RespaldoRegistro(@PrimaryKey val usuario: String, val archivo: String, val contenido: ByteArray)

@Dao
interface CuentasDao {
    @Query("SELECT * FROM cuentas_locales WHERE usuario = :usuario")
    suspend fun buscar(usuario: String): CuentaLocal?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(cuenta: CuentaLocal): Long

    @Upsert
    suspend fun guardar(cuenta: CuentaLocal)

    @Upsert
    suspend fun adjuntar(respaldo: RespaldoRegistro)

    @Query("DELETE FROM respaldos_registro WHERE usuario = :usuario")
    suspend fun quitarRespaldo(usuario: String)

    @Transaction
    suspend fun registrarPendiente(cuenta: CuentaLocal, respaldo: RespaldoRegistro) {
        require(insertar(cuenta) != -1L) { "Esta cuenta ya está guardada en este dispositivo." }
        adjuntar(respaldo)
    }

    @Transaction
    suspend fun confirmar(cuenta: CuentaLocal) {
        guardar(cuenta)
        quitarRespaldo(cuenta.usuario)
    }

    @Query("SELECT archivo FROM respaldos_registro WHERE usuario = :usuario")
    suspend fun nombreArchivo(usuario: String): String

    // Un PDF de 5 MB excede la capacidad de una sola fila en un CursorWindow.
    @Query("SELECT substr(contenido, :inicio, 262144) FROM respaldos_registro WHERE usuario = :usuario")
    suspend fun fragmento(usuario: String, inicio: Int): ByteArray

    @Transaction
    suspend fun respaldo(usuario: String): RespaldoRegistro {
        val salida = ByteArrayOutputStream()
        do {
            val parte = fragmento(usuario, salida.size() + 1)
            salida.write(parte)
        } while (parte.size == 262144)
        return RespaldoRegistro(usuario, nombreArchivo(usuario), salida.toByteArray())
    }

    @Query("UPDATE cuentas_locales SET nombre = :nombre, fotoBase64 = :foto WHERE usuario = :usuario")
    suspend fun guardarPerfil(usuario: String, nombre: String, foto: String?)

    @Query("DELETE FROM cuentas_locales WHERE usuario = :usuario AND verificador = :verificador")
    suspend fun eliminarCoincidencia(usuario: String, verificador: ByteArray): Int

    @Transaction
    suspend fun descartar(cuenta: CuentaLocal) {
        if (eliminarCoincidencia(cuenta.usuario, cuenta.verificador) != 0) quitarRespaldo(cuenta.usuario)
    }
}
