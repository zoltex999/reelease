package dev.zoltex.reelease.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "block_events", indices = [Index("timestamp")])
data class BlockEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val type: String,
)

@Entity(tableName = "pauses")
data class PauseRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val durationMinutes: Int,
    val reason: String,
)

data class EventStamp(val timestamp: Long, val packageName: String)

@Dao
interface ReeleaseDao {
    @Insert
    suspend fun insertEvent(event: BlockEvent)

    @Insert
    suspend fun insertPause(pause: PauseRecord)

    @Query("SELECT COUNT(*) FROM block_events")
    fun eventCount(): Flow<Int>

    @Query("SELECT timestamp, packageName FROM block_events WHERE timestamp >= :from")
    fun eventsSince(from: Long): Flow<List<EventStamp>>
}

@Database(entities = [BlockEvent::class, PauseRecord::class], version = 1, exportSchema = false)
abstract class ReeleaseDatabase : RoomDatabase() {
    abstract fun dao(): ReeleaseDao
}
