package ar.edu.dai.robotmonitor.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "robots")
data class RobotEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sector: String,
    val battery: Int,
    val status: String,
    val updatedAt: Long
)

/**
 * Fila única (id = 0) que registra la última consulta HTTP exitosa.
 * Permite distinguir, incluso tras muerte del proceso, "nunca sincronizado"
 * de "flota vacía confirmada por el servidor".
 */
@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val id: Int = 0,
    val lastSuccessAt: Long
)

@Dao
abstract class RobotDao {
    @Query("SELECT * FROM robots ORDER BY id")
    abstract fun observarTodos(): Flow<List<RobotEntity>>

    @Query("SELECT * FROM sync_meta WHERE id = 0")
    abstract fun observarSync(): Flow<SyncMetaEntity?>

    @Query("DELETE FROM robots")
    abstract suspend fun eliminarTodos()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertarTodos(robots: List<RobotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun guardarSync(meta: SyncMetaEntity)

    /**
     * Reemplazo atómico: la respuesta HTTP es una representación completa de la flota.
     * Si algo falla, la transacción hace rollback y se conservan los datos anteriores.
     * Los observadores de Room reciben un único cambio (nunca una tabla a medio escribir).
     */
    @Transaction
    open suspend fun reemplazarFlota(robots: List<RobotEntity>, syncedAt: Long) {
        eliminarTodos()
        insertarTodos(robots)
        guardarSync(SyncMetaEntity(0, syncedAt))
    }
}

@Database(entities = [RobotEntity::class, SyncMetaEntity::class], version = 2, exportSchema = false)
abstract class RobotDatabase : RoomDatabase() {
    abstract fun robotDao(): RobotDao

    companion object {
        @Volatile private var instance: RobotDatabase? = null
        fun get(context: Context): RobotDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext,
                RobotDatabase::class.java, "robots.db")
                // v1 nunca se integró en la app base: no hay datos reales que migrar.
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
