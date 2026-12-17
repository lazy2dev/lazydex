package app.lazydex.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import app.lazydex.domain.model.TypeConfig

@Entity(tableName = "type_configs")
data class TypeConfigEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(defaultValue = "folder") val icon: String = "folder",
    @ColumnInfo(defaultValue = "Item") val unitName: String = "Item",
    @ColumnInfo(defaultValue = "Track") val actionVerb: String = "Track",
    @ColumnInfo(defaultValue = "0") val isBuiltIn: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toDomain(): TypeConfig = TypeConfig(
        id = id,
        parentId = null,
        name = name,
        icon = icon,
        unitName = unitName,
        actionVerb = actionVerb,
        sortOrder = sortOrder,
        isBuiltIn = isBuiltIn,
        isHidden = isHidden,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
