package io.github.ruipereira1.simplecare.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "authorized_apps")
data class AuthorizedAppEntity(
    @PrimaryKey val packageName: String,
    val category: String,
    val position: Int,
)

@Entity(tableName = "favorite_contacts")
data class FavoriteContact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val number: String,
    val position: Int,
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val name: String,
    val value: String,
)

@Dao
interface AuthorizedAppDao {
    @Query("SELECT * FROM authorized_apps ORDER BY position")
    fun observe(): Flow<List<AuthorizedAppEntity>>

    @Query("SELECT * FROM authorized_apps ORDER BY position")
    suspend fun all(): List<AuthorizedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(apps: List<AuthorizedAppEntity>)

    @Query("DELETE FROM authorized_apps WHERE packageName = :packageName")
    suspend fun remove(packageName: String)
}

@Dao
interface FavoriteContactDao {
    @Query("SELECT * FROM favorite_contacts ORDER BY position, id")
    fun observe(): Flow<List<FavoriteContact>>

    @Query("SELECT * FROM favorite_contacts ORDER BY position, id")
    suspend fun all(): List<FavoriteContact>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(contacts: List<FavoriteContact>)

    @Query("DELETE FROM favorite_contacts WHERE id = :id")
    suspend fun remove(id: Long)
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings")
    fun observe(): Flow<List<SettingEntity>>

    @Query("SELECT value FROM settings WHERE name = :name")
    suspend fun get(name: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(settings: List<SettingEntity>)
}

@Database(
    entities = [AuthorizedAppEntity::class, FavoriteContact::class, SettingEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SimpleCareDatabase : RoomDatabase() {
    abstract fun apps(): AuthorizedAppDao
    abstract fun contacts(): FavoriteContactDao
    abstract fun settings(): SettingDao

    companion object {
        // Sem migração destrutiva: perder a configuração da família nunca é aceitável.
        fun create(context: Context): SimpleCareDatabase =
            Room.databaseBuilder(context, SimpleCareDatabase::class.java, "simplecare.db").build()
    }
}
