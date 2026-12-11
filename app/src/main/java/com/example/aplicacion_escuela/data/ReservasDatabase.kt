package com.example.aplicacion_escuela.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "borradores_reservas")
data class BorradorReserva(
    @PrimaryKey val cuenta: String,
    val espacioId: Long? = null,
    val fecha: String = "",
    val inicio: String = "",
    val termino: String = "",
    val actividad: String = "",
    val grupo: String = "",
    val asistentes: String = ""
)

@Dao
interface BorradorReservaDao {
    @Query("SELECT * FROM borradores_reservas WHERE cuenta = :cuenta")
    suspend fun buscar(cuenta: String): BorradorReserva?

    @Upsert
    suspend fun guardar(borrador: BorradorReserva)

    @Query("DELETE FROM borradores_reservas WHERE cuenta = :cuenta")
    suspend fun eliminar(cuenta: String)
}

@Database(entities = [BorradorReserva::class], version = 1, exportSchema = false)
abstract class ReservasDatabase : RoomDatabase() {
    abstract fun borradores(): BorradorReservaDao

    companion object {
        @Volatile private var instancia: ReservasDatabase? = null

        fun obtener(contexto: Context): ReservasDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                contexto.applicationContext,
                ReservasDatabase::class.java,
                "mpaz_reservas_local.db"
            ).build().also { instancia = it }
        }
    }
}
