package com.example.data.local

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

@Entity(tableName = "directory_members")
data class DirectoryMemberEntity(
    @PrimaryKey val rmId: String,
    val memberName: String,
    val mobile: String,
    val mobileDigits: String,
    val city: String,
    val photoPath: String,
    val source: String
)

@Dao
interface DirectoryDao {
    @Query("SELECT * FROM directory_members ORDER BY memberName ASC")
    fun observeAll(): Flow<List<DirectoryMemberEntity>>

    @Query("SELECT COUNT(*) FROM directory_members")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(members: List<DirectoryMemberEntity>)

    @Query("DELETE FROM directory_members WHERE source = 'SHEET'")
    suspend fun clearSheetRows()

    @Query("SELECT * FROM directory_members WHERE rmId = :rmId LIMIT 1")
    suspend fun findByRmId(rmId: String): DirectoryMemberEntity?
}

@Entity(tableName = "state_locations")
data class StateLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val country: String,
    val state: String,
    val district: String,
    val taluka: String,
    val village: String
)

enum class LocationLevel(val labelGu: String) {
    COUNTRY("દેશ"),
    STATE("રાજય"),
    DISTRICT("જીલ્લો"),
    TALUKA("તાલુકો"),
    VILLAGE("ગામ / શહેર")
}

@Dao
interface StateLocationDao {
    @Query("SELECT * FROM state_locations ORDER BY country ASC, state ASC, district ASC, taluka ASC, village ASC")
    fun observeAll(): Flow<List<StateLocationEntity>>

    @Query("SELECT COUNT(*) FROM state_locations")
    suspend fun count(): Int

    @Query("DELETE FROM state_locations")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<StateLocationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOne(item: StateLocationEntity): Long

    @Query("UPDATE state_locations SET country = :newVal WHERE LOWER(TRIM(country)) = LOWER(TRIM(:oldVal))")
    suspend fun renameCountry(oldVal: String, newVal: String): Int

    @Query("UPDATE state_locations SET state = :newVal WHERE (:country = '' OR LOWER(TRIM(country)) = LOWER(TRIM(:country))) AND LOWER(TRIM(state)) = LOWER(TRIM(:oldVal))")
    suspend fun renameState(country: String, oldVal: String, newVal: String): Int

    @Query("UPDATE state_locations SET district = :newVal WHERE (:state = '' OR LOWER(TRIM(state)) = LOWER(TRIM(:state))) AND LOWER(TRIM(district)) = LOWER(TRIM(:oldVal))")
    suspend fun renameDistrict(state: String, oldVal: String, newVal: String): Int

    @Query("UPDATE state_locations SET taluka = :newVal WHERE (:district = '' OR LOWER(TRIM(district)) = LOWER(TRIM(:district))) AND LOWER(TRIM(taluka)) = LOWER(TRIM(:oldVal))")
    suspend fun renameTaluka(district: String, oldVal: String, newVal: String): Int

    @Query("UPDATE state_locations SET village = :newVal WHERE (:taluka = '' OR LOWER(TRIM(taluka)) = LOWER(TRIM(:taluka))) AND LOWER(TRIM(village)) = LOWER(TRIM(:oldVal))")
    suspend fun renameVillage(taluka: String, oldVal: String, newVal: String): Int

    @Query("DELETE FROM state_locations WHERE LOWER(TRIM(country)) = LOWER(TRIM(:value))")
    suspend fun deleteByCountry(value: String): Int

    @Query("DELETE FROM state_locations WHERE (:country = '' OR LOWER(TRIM(country)) = LOWER(TRIM(:country))) AND LOWER(TRIM(state)) = LOWER(TRIM(:value))")
    suspend fun deleteByState(country: String, value: String): Int

    @Query("DELETE FROM state_locations WHERE (:state = '' OR LOWER(TRIM(state)) = LOWER(TRIM(:state))) AND LOWER(TRIM(district)) = LOWER(TRIM(:value))")
    suspend fun deleteByDistrict(state: String, value: String): Int

    @Query("DELETE FROM state_locations WHERE (:district = '' OR LOWER(TRIM(district)) = LOWER(TRIM(:district))) AND LOWER(TRIM(taluka)) = LOWER(TRIM(:value))")
    suspend fun deleteByTaluka(district: String, value: String): Int

    @Query("DELETE FROM state_locations WHERE (:taluka = '' OR LOWER(TRIM(taluka)) = LOWER(TRIM(:taluka))) AND LOWER(TRIM(village)) = LOWER(TRIM(:value))")
    suspend fun deleteByVillage(taluka: String, value: String): Int
}

@Database(
    entities = [DirectoryMemberEntity::class, StateLocationEntity::class],
    version = 2,
    exportSchema = false
)
abstract class DirectoryDatabase : RoomDatabase() {
    abstract fun directoryDao(): DirectoryDao
    abstract fun stateLocationDao(): StateLocationDao

    companion object {
        @Volatile
        private var INSTANCE: DirectoryDatabase? = null

        fun getInstance(context: Context): DirectoryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DirectoryDatabase::class.java,
                    "sgv_mandir_directory.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
