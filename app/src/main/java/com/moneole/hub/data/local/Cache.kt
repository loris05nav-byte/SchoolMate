package com.moneole.hub.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

/** Réponse brute (partie "data") d'un appel API, conservée pour l'usage hors ligne. */
@Entity(tableName = "api_cache")
data class CacheEntity(
    @PrimaryKey @ColumnInfo(name = "cache_key") val cacheKey: String,
    @ColumnInfo(name = "json") val json: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM api_cache WHERE cache_key = :key LIMIT 1")
    suspend fun get(key: String): CacheEntity?

    @Upsert
    suspend fun put(entity: CacheEntity)

    @Query("DELETE FROM api_cache")
    suspend fun clear()
}

@Database(entities = [CacheEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "monecole-cache.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
