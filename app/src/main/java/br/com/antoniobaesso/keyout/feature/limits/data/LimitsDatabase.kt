package br.com.antoniobaesso.keyout.feature.limits.data

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity
data class AppLimit(
    @PrimaryKey val packageName: String,
    val minutes: Int,
    /** Dias em que vale, um bit por dia a partir de segunda. Os limites antigos valem todos os dias. */
    @ColumnInfo(defaultValue = "127") val days: Int,
)

@Entity(primaryKeys = ["day", "packageName"])
data class DailyUsage(val day: String, val packageName: String, val usedMs: Long)

/** Nome de um app do histórico, guardado para continuar legível depois de desinstalado. */
@Entity
data class KnownApp(@PrimaryKey val packageName: String, val name: String)

data class NamedUsage(val day: String, val packageName: String, val name: String, val usedMs: Long)

/** Até que instante o uso do dia já foi somado em [DailyUsage]. */
@Entity
data class MeasuredDay(@PrimaryKey val day: String, val untilMs: Long)

@Entity(primaryKeys = ["day", "packageName"])
data class ExtraTime(val day: String, val packageName: String, val extraMs: Long)

@Dao
abstract class LimitsDao {
    @Query("SELECT * FROM AppLimit")
    abstract suspend fun limits(): List<AppLimit>

    @Upsert
    abstract suspend fun saveLimit(limit: AppLimit)

    @Query("DELETE FROM AppLimit WHERE packageName = :packageName")
    abstract suspend fun deleteLimit(packageName: String)

    @Query("SELECT * FROM ExtraTime WHERE day = :day")
    abstract suspend fun extra(day: String): List<ExtraTime>

    @Query("SELECT extraMs FROM ExtraTime WHERE day = :day AND packageName = :packageName")
    protected abstract suspend fun extraOf(day: String, packageName: String): Long?

    @Upsert
    protected abstract suspend fun saveExtra(extra: ExtraTime)

    @Transaction
    open suspend fun addExtra(day: String, packageName: String, ms: Long) =
        saveExtra(ExtraTime(day, packageName, (extraOf(day, packageName) ?: 0) + ms))

    @Query("SELECT * FROM DailyUsage WHERE day = :day")
    abstract suspend fun usage(day: String): List<DailyUsage>

    @Query("SELECT untilMs FROM MeasuredDay WHERE day = :day")
    abstract suspend fun measuredUntil(day: String): Long?

    @Upsert
    protected abstract suspend fun saveUsage(usage: List<DailyUsage>)

    @Upsert
    protected abstract suspend fun saveMeasured(day: MeasuredDay)

    @Query("SELECT DISTINCT packageName FROM DailyUsage WHERE packageName NOT IN (SELECT packageName FROM KnownApp)")
    abstract suspend fun unnamedPackages(): List<String>

    @Upsert
    abstract suspend fun saveNames(apps: List<KnownApp>)

    @Query("SELECT MIN(day) FROM DailyUsage JOIN KnownApp USING (packageName)")
    abstract fun firstNamedDay(): Flow<String?>

    @Query(
        "SELECT day, packageName, name, usedMs FROM DailyUsage JOIN KnownApp USING (packageName) " +
            "WHERE day BETWEEN :first AND :last ORDER BY day, usedMs DESC",
    )
    abstract fun namedUsage(first: String, last: String): Flow<List<NamedUsage>>

    /** Junto, para o mesmo trecho nunca ser somado duas vezes nem perdido. */
    @Transaction
    open suspend fun saveUsage(day: MeasuredDay, usage: List<DailyUsage>) {
        saveUsage(usage)
        saveMeasured(day)
    }
}

/** O arquivo [NAME] fica fora do backup: ver backup_rules.xml e data_extraction_rules.xml. */
@Database(
    entities = [AppLimit::class, DailyUsage::class, MeasuredDay::class, ExtraTime::class, KnownApp::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class LimitsDatabase : RoomDatabase() {
    abstract fun dao(): LimitsDao

    companion object {
        const val NAME = "keyout.db"
    }
}
