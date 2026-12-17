package app.lazydex.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import app.lazydex.data.local.entity.TypeConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TypeConfigDao {
    @Query("SELECT * FROM type_configs ORDER BY sortOrder ASC, createdAt ASC")
    fun observeTopLevelTypes(): Flow<List<TypeConfigEntity>>

    @Query("SELECT * FROM type_configs ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAll(): List<TypeConfigEntity>

    @Query("SELECT * FROM type_configs WHERE UPPER(id) = UPPER(:id) LIMIT 1")
    suspend fun getById(id: String): TypeConfigEntity?

    @Query("SELECT COUNT(*) FROM type_configs WHERE isHidden = 0")
    suspend fun countVisible(): Int

    @Upsert
    suspend fun upsert(entity: TypeConfigEntity)

    @Query(
        """
        UPDATE type_configs
        SET name = :name, unitName = :unitName, actionVerb = :actionVerb, icon = :icon, updatedAt = :now
        WHERE id = :id
        """
    )
    suspend fun updateMetadata(
        id: String,
        name: String,
        unitName: String,
        actionVerb: String,
        icon: String,
        now: Long,
    )

    @Query("UPDATE type_configs SET isHidden = :hidden, updatedAt = :now WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean, now: Long)

    @Query("UPDATE type_configs SET sortOrder = :sortOrder, updatedAt = :now WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int, now: Long)

    @Transaction
    suspend fun reorderAll(orderedIds: List<String>, now: Long) {
        orderedIds.forEachIndexed { index, id ->
            updateSortOrder(id = id, sortOrder = index, now = now)
        }
    }

    @Query("UPDATE media_items SET type = :newType, updatedAt = :now WHERE UPPER(type) = UPPER(:oldType)")
    suspend fun reassignMediaType(oldType: String, newType: String, now: Long)

    @Query("DELETE FROM type_configs WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomById(id: String): Int
}
