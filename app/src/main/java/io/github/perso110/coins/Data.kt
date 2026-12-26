package io.github.perso110.coins

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    /** JSON object holding the additional fields. */
    @ColumnInfo(defaultValue = "{}") val extra: String = "{}",
    /** Zero unless the coin is in the recycle bin. */
    @ColumnInfo(defaultValue = "0") val deletedAt: Long = 0,
)

@Dao
interface CoinDao {
    @Query("SELECT * FROM Coin ORDER BY createdAt DESC") fun all(): Flow<List<Coin>>
    @Query("SELECT * FROM Coin") suspend fun snapshot(): List<Coin>
    @Upsert suspend fun save(coin: Coin)
    @Delete suspend fun delete(coin: Coin)
}

val V1_TO_V2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Coin ADD COLUMN extra TEXT NOT NULL DEFAULT '{}'")
        db.execSQL("ALTER TABLE Coin ADD COLUMN deletedAt INTEGER NOT NULL DEFAULT 0")
    }
}

// Future versions must add a Migration; never use destructive migration.
@Database(entities = [Coin::class], version = 2, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun coins(): CoinDao

    companion object {
        @Volatile private var instance: Db? = null
        fun get(context: Context): Db = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, Db::class.java, "coins.db")
                .addMigrations(V1_TO_V2).build().also { instance = it }
        }
    }
}
