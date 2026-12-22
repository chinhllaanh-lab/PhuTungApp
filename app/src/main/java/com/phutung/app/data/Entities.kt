package com.phutung.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "brands")
data class BrandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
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
    val engineCode: String = ""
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
    val category: String,          // VD: Lọc, Điện, Gioăng, Cảm biến
    val partCode: String,          // Mã OEM / mã phụ tùng
    val name: String,
    val specsJson: String = "{}",  // Lưu dạng JSON: {"Ren":"M20x1.5","Đường kính":"93mm"}
    val equivalents: String = "",  // Mã tương đương, phân tách bằng dấu phẩy hoặc xuống dòng
    val notes: String = ""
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
    val relativePath: String,      // VD: images/part_1_1734880000.jpg
    val caption: String = ""
)