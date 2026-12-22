package com.phutung.app.data

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "brands")
data class BrandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "''")
    val avatarPath: String = "" // VD: avatars/brand_1.jpg
)

@Entity(
    tableName = "vehicle_models",
    foreignKeys = [ForeignKey(
        entity = BrandEntity::class,
        parentColumns = ["id"],
        childColumns = ["brandId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("brandId")]
)
data class VehicleModelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val brandId: Long,
    val name: String,
    val yearRange: String = "",
    val engineCode: String = "",
    @ColumnInfo(defaultValue = "''")
    val avatarPath: String = "" // VD: avatars/model_1.jpg
)

@Entity(
    tableName = "parts",
    foreignKeys = [ForeignKey(
        entity = VehicleModelEntity::class,
        parentColumns = ["id"],
        childColumns = ["modelId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("modelId")]
)
data class PartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelId: Long,
    val category: String,
    val partCode: String,
    val name: String,
    val specsJson: String = "{}",
    val equivalents: String = "",
    val notes: String = "",
    @ColumnInfo(defaultValue = "''")
    val thumbnailPath: String = "" // Ảnh đại diện hiển thị nhanh trên thẻ
)

@Entity(
    tableName = "part_images",
    foreignKeys = [ForeignKey(
        entity = PartEntity::class,
        parentColumns = ["id"],
        childColumns = ["partId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("partId")]
)
data class PartImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partId: Long,
    val relativePath: String,
    val caption: String = ""
)
