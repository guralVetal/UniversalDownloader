package app.yoinks.android.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.ErrorType
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY created_at DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    fun observe(id: Long): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun get(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status IN (:statuses) ORDER BY created_at ASC")
    suspend fun getByStatus(statuses: List<DownloadStatus>): List<DownloadEntity>

    @Query("SELECT COUNT(*) FROM downloads WHERE status IN (:statuses)")
    fun observeCount(statuses: List<DownloadStatus>): Flow<Int>

    @Insert
    suspend fun insert(entity: DownloadEntity): Long

    @Update
    suspend fun update(entity: DownloadEntity)

    @Query("UPDATE downloads SET status = :status, updated_at = :now WHERE id = :id")
    suspend fun updateStatus(id: Long, status: DownloadStatus, now: Long = System.currentTimeMillis())

    @Query(
        "UPDATE downloads SET status = :status, error_type = :errorType, error_detail = :detail, updated_at = :now WHERE id = :id",
    )
    suspend fun updateStatusWithError(
        id: Long,
        status: DownloadStatus,
        errorType: ErrorType?,
        detail: String?,
        now: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE downloads SET downloaded_bytes = :downloaded, total_bytes = :total, updated_at = :now WHERE id = :id")
    suspend fun updateProgress(id: Long, downloaded: Long, total: Long?, now: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET file_missing = :missing WHERE id = :id")
    suspend fun setFileMissing(id: Long, missing: Boolean)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM downloads WHERE status IN (:statuses)")
    suspend fun deleteByStatus(statuses: List<DownloadStatus>)
}
