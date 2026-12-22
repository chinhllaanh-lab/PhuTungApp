package com.phutung.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PartDao {
    @Query("SELECT * FROM brands ORDER BY name ASC")
    fun observeBrands(): Flow<List<BrandEntity>>

    @Insert
    suspend fun insertBrand(brand: BrandEntity): Long

    @Query("SELECT * FROM vehicle_models WHERE brandId = :brandId ORDER BY name ASC")
    fun observeModels(brandId: Long): Flow<List<VehicleModelEntity>>

    @Insert
    suspend fun insertModel(model: VehicleModelEntity): Long

    @Query("SELECT * FROM parts WHERE modelId = :modelId ORDER BY category, name ASC")
    fun observePartsByModel(modelId: Long): Flow<List<PartEntity>>

    @Query("""
        SELECT * FROM parts
        WHERE partCode LIKE '%' || :q || '%'
           OR name LIKE '%' || :q || '%'
           OR category LIKE '%' || :q || '%'
           OR equivalents LIKE '%' || :q || '%'
           OR specsJson LIKE '%' || :q || '%'
        ORDER BY name ASC
    """)
    fun searchParts(q: String): Flow<List<PartEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPart(part: PartEntity): Long

    @Update
    suspend fun updatePart(part: PartEntity)

    @Query("UPDATE parts SET thumbnailPath = :thumbnailPath WHERE id = :partId")
    suspend fun updatePartThumbnail(partId: Long, thumbnailPath: String)

    @Delete
    suspend fun deletePart(part: PartEntity)

    @Query("SELECT * FROM part_images WHERE partId = :partId ORDER BY id ASC")
    fun observeImages(partId: Long): Flow<List<PartImageEntity>>

    @Insert
    suspend fun insertImage(image: PartImageEntity): Long

    @Query("SELECT * FROM brands")
    suspend fun getAllBrands(): List<BrandEntity>

    @Query("SELECT * FROM vehicle_models")
    suspend fun getAllModels(): List<VehicleModelEntity>

    @Query("SELECT * FROM parts")
    suspend fun getAllParts(): List<PartEntity>

    @Query("SELECT * FROM part_images")
    suspend fun getAllImages(): List<PartImageEntity>
}