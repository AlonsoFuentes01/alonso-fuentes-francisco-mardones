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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "borradores_reservas")
data class BorradorReserva(
    @PrimaryKey val cuenta: String,
    val espacioId: Long? = null,
    val fecha: String = "",
    val inicio: String = "",
    val termino: String = "",
    val actividad: String = "",
    val grupo: String = "",
    val asistentes: String = "",
    @androidx.room.ColumnInfo(defaultValue = "'BORRADOR'")
    val estadoLocal: String = "BORRADOR"
)

@Entity(tableName = "espacios_cache", primaryKeys = ["cuenta", "id"])
data class EspacioCache(val cuenta: String, val id: Long, val nombre: String, val capacidad: Int)

@Dao
interface BorradorReservaDao {
    @Query("SELECT * FROM borradores_reservas WHERE cuenta = :cuenta")
    suspend fun buscar(cuenta: String): BorradorReserva?

    @Query("SELECT * FROM espacios_cache WHERE cuenta = :cuenta ORDER BY nombre")
    suspend fun buscarEspacios(cuenta: String): List<EspacioCache>

    @Query("DELETE FROM espacios_cache WHERE cuenta = :cuenta")
    suspend fun borrarEspacios(cuenta: String)

    @androidx.room.Insert
    suspend fun insertarEspacios(espacios: List<EspacioCache>)

    @androidx.room.Transaction
    suspend fun guardarEspacios(cuenta: String, espacios: List<EspacioReserva>) {
        borrarEspacios(cuenta)
        insertarEspacios(espacios.map { EspacioCache(cuenta, it.id, it.nombre, it.capacidad) })
    }

    @Upsert
    suspend fun guardar(borrador: BorradorReserva)

    @Query("DELETE FROM borradores_reservas WHERE cuenta = :cuenta")
    suspend fun eliminar(cuenta: String)
}

@Database(entities = [BorradorReserva::class, EspacioCache::class, CuentaLocal::class, RespaldoRegistro::class], version = 4, exportSchema = false)
abstract class ReservasDatabase : RoomDatabase() {
    abstract fun borradores(): BorradorReservaDao

    abstract fun cuentas(): CuentasDao

    companion object {
        private val migracionPerfil = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cuentas_locales ADD COLUMN fotoBase64 TEXT")
            }
        }

        private val migracionCuentas = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE cuentas_locales (usuario TEXT NOT NULL PRIMARY KEY, nombre TEXT NOT NULL, " +
                    "rol TEXT NOT NULL, sal BLOB NOT NULL, verificador BLOB NOT NULL, pendiente INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE respaldos_registro (usuario TEXT NOT NULL PRIMARY KEY, archivo TEXT NOT NULL, contenido BLOB NOT NULL)")
            }
        }

        private val migracion = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS espacios_cache " +
                        "(cuenta TEXT NOT NULL, id INTEGER NOT NULL, nombre TEXT NOT NULL, " +
                        "capacidad INTEGER NOT NULL, PRIMARY KEY (cuenta, id))"
                )
                db.execSQL("ALTER TABLE borradores_reservas ADD COLUMN estadoLocal TEXT NOT NULL DEFAULT 'BORRADOR'")
            }
        }

        @Volatile private var instancia: ReservasDatabase? = null

        fun obtener(contexto: Context): ReservasDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                contexto.applicationContext,
                ReservasDatabase::class.java,
                "mpaz_reservas_local.db"
            ).addMigrations(migracion, migracionCuentas, migracionPerfil).build().also { instancia = it }
        }
    }
}
