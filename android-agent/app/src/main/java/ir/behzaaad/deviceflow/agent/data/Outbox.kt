package ir.behzaaad.deviceflow.agent.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import org.json.JSONObject

@Entity(tableName = "outbox")
data class OutboxItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val refId: String,
    val payload: String,
    val createdAt: Long,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
)

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insert(item: OutboxItem): Long

    @Query("SELECT * FROM outbox WHERE nextAttemptAt <= :now ORDER BY id ASC LIMIT :limit")
    fun due(now: Long, limit: Int): List<OutboxItem>

    @Delete
    fun delete(item: OutboxItem)

    @Update
    fun update(item: OutboxItem)

    @Query("SELECT COUNT(*) FROM outbox")
    fun count(): Int
}

@Database(entities = [OutboxItem::class], version = 1, exportSchema = false)
abstract class AgentDatabase : RoomDatabase() {
    abstract fun outboxDao(): OutboxDao

    companion object {
        @Volatile
        private var instance: AgentDatabase? = null

        fun get(context: Context): AgentDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AgentDatabase::class.java,
                    "agent_outbox.db",
                ).build().also { instance = it }
            }
    }
}

/**
 * Durable queue for status reports. A report is saved before the network call.
 * Failed reports stay in the queue and are sent again in order.
 */
class StatusOutbox(context: Context) {
    private val dao = AgentDatabase.get(context).outboxDao()

    @Synchronized
    fun enqueueStatus(messageId: String, payload: JSONObject) {
        val now = System.currentTimeMillis()
        dao.insert(
            OutboxItem(
                kind = KIND_STATUS,
                refId = messageId,
                payload = payload.toString(),
                createdAt = now,
                nextAttemptAt = now,
            ),
        )
    }

    fun count(): Int = dao.count()

    /** Sends queued reports in order. Stops at the first temporary error. */
    @Synchronized
    fun flush(api: DeviceFlowApi) {
        val due = dao.due(System.currentTimeMillis(), 50)
        for (item in due) {
            try {
                if (item.kind == KIND_STATUS) {
                    api.reportStatus(item.refId, JSONObject(item.payload))
                }
                dao.delete(item)
            } catch (ex: Exception) {
                if (isPermanentError(ex)) {
                    // The backend rejected this report (for example, message not found).
                    dao.delete(item)
                    continue
                }
                val attempts = item.attempts + 1
                val delay = minOf(30_000L, 2_000L shl minOf(attempts, 4))
                dao.update(
                    item.copy(
                        attempts = attempts,
                        nextAttemptAt = System.currentTimeMillis() + delay,
                    ),
                )
                return
            }
        }
    }

    private fun isPermanentError(ex: Exception): Boolean {
        val message = ex.message ?: return false
        val code = Regex("^HTTP (\\d{3})").find(message)?.groupValues?.get(1)?.toIntOrNull()
            ?: return false
        return code in 400..499 && code != 408 && code != 429
    }

    companion object {
        private const val KIND_STATUS = "status"
    }
}
