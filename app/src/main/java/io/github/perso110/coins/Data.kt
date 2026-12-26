package io.github.perso110.coins

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Entity
data class Coin(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val denomination: String = "",
    val country: String = "",
    val currency: String = "",
    val year: String = "",
    val notes: String = "",
    val frontOriginal: String,
    val frontCrop: String,
    val backOriginal: String,
    val backCrop: String,
    val mainIsBack: Boolean = false,
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface CoinDao {
    @Query("SELECT * FROM Coin ORDER BY createdAt DESC") fun all(): Flow<List<Coin>>
    @Upsert suspend fun save(coin: Coin)
    @Delete suspend fun delete(coin: Coin)
}

// Future versions must add a Migration; never use destructive migration.
@Database(entities = [Coin::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun coins(): CoinDao

    companion object {
        @Volatile private var instance: Db? = null
        fun get(context: Context): Db = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, Db::class.java, "coins.db")
                .build().also { instance = it }
        }
    }
}
