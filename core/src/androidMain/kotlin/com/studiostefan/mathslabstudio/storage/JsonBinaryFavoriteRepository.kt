package com.studiostefan.mathslabstudio.storage

import android.content.Context
import android.system.Os
import com.studiostefan.mathslabstudio.core.favorites.FavoriteDraft
import com.studiostefan.mathslabstudio.core.favorites.FavoriteMetadata
import com.studiostefan.mathslabstudio.core.favorites.FavoriteRepository
import com.studiostefan.mathslabstudio.core.favorites.PopulationBinaryCodec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Private hybrid JSON/binary favorites in filesDir/life/favorites/{UUID}. */
class JsonBinaryFavoriteRepository(context: Context) : FavoriteRepository {
    private val root = File(context.filesDir, "life/favorites")
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    override suspend fun list(): List<FavoriteMetadata> = withContext(Dispatchers.IO) { synchronized(lock) {
        root.listFiles()?.asSequence()?.filter(File::isDirectory)?.mapNotNull { folder ->
            runCatching { readMetadata(folder) }.getOrNull()
        }?.sortedByDescending(FavoriteMetadata::createdAtEpochMillis)?.toList().orEmpty()
    } }

    override suspend fun population(id: String): LongArray = withContext(Dispatchers.IO) { synchronized(lock) {
        val folder = folderFor(id)
        val metadata = readMetadata(folder)
        val populationFile = File(folder, POPULATION_FILE)
        require(populationFile.length() in PopulationBinaryCodec.HEADER_BYTES.toLong()..(PopulationBinaryCodec.HEADER_BYTES + PopulationBinaryCodec.MAX_POPULATION * 8L)) { "Taille de population invalide" }
        val packed = PopulationBinaryCodec.decode(populationFile.readBytes())
        require(packed.size == metadata.populationCount) { "La population ne correspond pas aux métadonnées" }
        packed
    } }

    override suspend fun create(draft: FavoriteDraft, packedPopulation: LongArray): FavoriteMetadata = withContext(Dispatchers.IO) { synchronized(lock) {
        require(draft.name.isNotBlank()) { "Le nom du favori est obligatoire" }
        require(packedPopulation.size <= PopulationBinaryCodec.MAX_POPULATION)
        require(draft.cameraCenterX.isFinite() && draft.cameraCenterY.isFinite() && draft.cameraPixelsPerCell.isFinite() && draft.cameraPixelsPerCell > 0)
        val metadata = FavoriteMetadata(
            id = UUID.randomUUID().toString(), name = draft.name.trim(), description = draft.description.trim(),
            createdAtEpochMillis = System.currentTimeMillis(), populationCount = packedPopulation.size,
            randomWidth = draft.randomWidth, randomHeight = draft.randomHeight,
            randomDensityPercent = draft.randomDensityPercent, randomSeed = draft.randomSeed,
            randomAlgorithmVersion = draft.randomAlgorithmVersion, cameraCenterX = draft.cameraCenterX,
            cameraCenterY = draft.cameraCenterY, cameraPixelsPerCell = draft.cameraPixelsPerCell,
        )
        val folder = folderFor(metadata.id)
        check(folder.mkdirs()) { "Impossible de créer le dossier du favori" }
        try {
            writeAtomic(File(folder, POPULATION_FILE), PopulationBinaryCodec.encode(packedPopulation))
            writeMetadata(folder, metadata)
        } catch (failure: Throwable) {
            folder.deleteRecursively()
            throw failure
        }
        metadata
    } }

    override suspend fun update(metadata: FavoriteMetadata) = withContext(Dispatchers.IO) { synchronized(lock) {
        require(metadata.name.isNotBlank()) { "Le nom du favori est obligatoire" }
        val folder = folderFor(metadata.id)
        val current = readMetadata(folder)
        require(current.populationCount == metadata.populationCount) { "Un favori LG01.2 ne peut changer que ses métadonnées texte" }
        writeMetadata(folder, metadata.copy(name = metadata.name.trim(), description = metadata.description.trim()))
    } }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) { synchronized(lock) {
        val folder = folderFor(id)
        if (folder.exists()) check(folder.deleteRecursively()) { "Impossible de supprimer le favori" }
    } }

    private fun folderFor(id: String): File {
        require(UUID_REGEX.matches(id)) { "Identifiant de favori invalide" }
        return File(root, id)
    }

    private fun readMetadata(folder: File): FavoriteMetadata {
        val metadataFile = File(folder, METADATA_FILE)
        require(metadataFile.length() in 1..1_048_576) { "Taille de métadonnées invalide" }
        val envelope = json.decodeFromString<FavoriteEnvelope>(metadataFile.readText(Charsets.UTF_8))
        require(envelope.schemaVersion == SCHEMA_VERSION) { "Version de favori non prise en charge" }
        val record = envelope.metadata
        require(record.id == folder.name && record.populationCount in 0..PopulationBinaryCodec.MAX_POPULATION) { "Métadonnées de favori incohérentes" }
        return record
    }

    private fun writeMetadata(folder: File, metadata: FavoriteMetadata) {
        writeAtomic(File(folder, METADATA_FILE), json.encodeToString(FavoriteEnvelope.serializer(), FavoriteEnvelope(SCHEMA_VERSION, metadata)).toByteArray(Charsets.UTF_8))
    }

    private fun writeAtomic(target: File, bytes: ByteArray) {
        val temporary = File(target.parentFile, target.name + ".tmp")
        try {
            FileOutputStream(temporary).use { output -> output.write(bytes); output.fd.sync() }
            Os.rename(temporary.absolutePath, target.absolutePath)
        } catch (failure: Exception) {
            temporary.delete()
            throw failure
        }
    }

    @Serializable private data class FavoriteEnvelope(val schemaVersion: Int, val metadata: FavoriteMetadata)

    private companion object {
        const val SCHEMA_VERSION = 1
        const val METADATA_FILE = "metadata.json"
        const val POPULATION_FILE = "population.bin"
        val UUID_REGEX = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        val lock = Any()
    }
}
