package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "telemetry_records")
data class TelemetryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val generatedTodayKwh: Float,
    val consumedTodayKwh: Float,
    val gridImportTodayKwh: Float,
    val selfConsumptionPercent: Int,
    val pvPowerW: Int,
    val pvVoltageV: Float,
    val pvCurrentA: Float,
    val loadPowerW: Int,
    val gridPowerW: Int,
    val gridVoltageV: Float,
    val gridOnline: Boolean,
    val batterySocPercent: Int,
    val batteryVoltageV: Float,
    val batteryPowerW: Int,
    val batteryTempC: Int,
    val estimatedAutonomyMinutes: Int,
    val isCharging: Boolean,
    val inverterTempC: Int
)

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val timestampMs: Long,
    val category: String,
    val severity: String,
    val isRead: Boolean = false
)

@Dao
interface EnergyDao {
    @Query("SELECT * FROM telemetry_records ORDER BY timestampMs DESC LIMIT 1")
    fun observeLatestTelemetry(): Flow<TelemetryEntity?>

    @Query("SELECT * FROM telemetry_records WHERE timestampMs >= :sinceMs ORDER BY timestampMs ASC")
    fun observeTelemetrySince(sinceMs: Long): Flow<List<TelemetryEntity>>

    @Query("SELECT * FROM telemetry_records ORDER BY timestampMs DESC LIMIT 1")
    suspend fun getLatestTelemetry(): TelemetryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTelemetry(record: TelemetryEntity)

    @Query("DELETE FROM telemetry_records")
    suspend fun clearTelemetry()

    @Query("SELECT * FROM alerts ORDER BY timestampMs DESC LIMIT 100")
    fun observeAlerts(): Flow<List<AlertEntity>>

    @Query("SELECT COUNT(*) FROM alerts WHERE isRead = 0")
    fun observeUnreadAlertCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity)

    @Query("UPDATE alerts SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllAlertsRead()

    @Query("DELETE FROM alerts")
    suspend fun clearAlerts()
}

@Database(entities = [TelemetryEntity::class, AlertEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun energyDao(): EnergyDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "my_home_energy.db"
                ).build().also { instance = it }
            }
        }
    }
}
