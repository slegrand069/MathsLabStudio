package com.studiostefan.mathslabstudio.core.favorites

import kotlinx.serialization.Serializable

@Serializable
data class FavoriteMetadata(
    val id: String,
    val name: String,
    val description: String = "",
    val createdAtEpochMillis: Long,
    val populationCount: Int,
    val randomWidth: Int? = null,
    val randomHeight: Int? = null,
    val randomDensityPercent: Double? = null,
    val randomSeed: Long? = null,
    val randomAlgorithmVersion: Int? = null,
    val cameraCenterX: Double = 0.0,
    val cameraCenterY: Double = 0.0,
    val cameraPixelsPerCell: Double = 16.0,
)

data class FavoriteDraft(
    val name: String,
    val description: String,
    val randomWidth: Int? = null,
    val randomHeight: Int? = null,
    val randomDensityPercent: Double? = null,
    val randomSeed: Long? = null,
    val randomAlgorithmVersion: Int? = null,
    val cameraCenterX: Double = 0.0,
    val cameraCenterY: Double = 0.0,
    val cameraPixelsPerCell: Double = 16.0,
)

/** Local favorite metadata and exact generation-zero coordinates. */
interface FavoriteRepository {
    suspend fun list(): List<FavoriteMetadata>
    suspend fun population(id: String): LongArray
    suspend fun create(draft: FavoriteDraft, packedPopulation: LongArray): FavoriteMetadata
    suspend fun update(metadata: FavoriteMetadata)
    suspend fun delete(id: String)
}
