package me.lucky.silence

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RenameTable
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber

@Database(
    entities = [AllowNumber::class, NumberRule::class, ScreeningLog::class],
    version = 4,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = AutoMigration1to2::class)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun allowNumberDao(): AllowNumberDao
    abstract fun numberRuleDao(): NumberRuleDao
    abstract fun screeningLogDao(): ScreeningLogDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        private const val DATABASE_NAME = "app.db"

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context).also { instance = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room
                .databaseBuilder(context.applicationContext, AppDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                .allowMainThreadQueries()
                .build()
        }
    }
}

@RenameTable(fromTableName = "sms_filter", toTableName = "tmp_number")
class AutoMigration1to2 : AutoMigrationSpec

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tmp_number RENAME TO allow_number")
        db.execSQL("ALTER TABLE allow_number RENAME COLUMN ts_created TO ttl")
        db.execSQL(
            "UPDATE allow_number SET ttl = ttl + ${AllowNumberDao.INACTIVE_DURATION}"
        )
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `number_rule` (
                `uid` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `pattern` TEXT NOT NULL,
                `rule_type` TEXT NOT NULL,
                `match_mode` TEXT NOT NULL,
                `label` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_number_rule_pattern_rule_type_match_mode` ON `number_rule` (`pattern`, `rule_type`, `match_mode`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_number_rule_rule_type` ON `number_rule` (`rule_type`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `screening_log` (
                `uid` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `phone_number` TEXT NOT NULL,
                `contact_name` TEXT,
                `timestamp` INTEGER NOT NULL,
                `sim_slot` INTEGER NOT NULL,
                `action` TEXT NOT NULL,
                `reason_code` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_screening_log_timestamp` ON `screening_log` (`timestamp`)"
        )
    }
}

@Dao
interface AllowNumberDao {
    companion object {
        // outdated
        const val INACTIVE_DURATION = 48 * 60 * 60L
    }

    @Insert
    fun insert(obj: AllowNumber)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(obj: AllowNumber)

    @Query("UPDATE allow_number SET ttl = :ts WHERE phone_number = :phoneNumber")
    fun updateTimestamp(ts: Long, phoneNumber: String)

    @Query("DELETE FROM allow_number WHERE ttl < :ts")
    fun deleteAfterEnds(ts: Long)

    @Query("DELETE FROM allow_number WHERE uid = :uid")
    fun deleteById(uid: Int)

    @Query("DELETE FROM allow_number WHERE phone_number = :phoneNumber")
    fun deleteByPhoneNumber(phoneNumber: String)

    @Query("DELETE FROM allow_number")
    fun deleteAll()

    @Query("SELECT * FROM allow_number WHERE ttl > :ts ORDER BY ttl ASC")
    fun selectBeforeEnds(ts: Long): List<AllowNumber>

    fun selectActive() = selectBeforeEnds(Utils.currentTimeSeconds())
    fun deleteExpired() = deleteAfterEnds(Utils.currentTimeSeconds())
    fun update(obj: AllowNumber) = updateTimestamp(obj.ttl, obj.phoneNumber)
}

@Entity(
    indices = [Index(value = ["phone_number"], unique = true), Index(value = ["ttl"])],
    tableName = "allow_number",
)
data class AllowNumber(
    @PrimaryKey(autoGenerate = true) val uid: Int,
    @ColumnInfo(name = "phone_number") val phoneNumber: String,
    @ColumnInfo(name = "ttl") val ttl: Long,
) {
    companion object {
        fun new(phoneNumber: Phonenumber.PhoneNumber, minutes: Int): AllowNumber {
            return AllowNumber(
                0,
                PhoneNumberUtil
                    .getInstance()
                    .format(phoneNumber, PhoneNumberUtil.PhoneNumberFormat.E164),
                Utils.currentTimeSeconds() + minutes.coerceAtLeast(1) * 60L,
            )
        }

        fun fromRaw(rawNumber: String, minutes: Int): AllowNumber {
            return AllowNumber(
                0,
                rawNumber.trim(),
                Utils.currentTimeSeconds() + minutes.coerceAtLeast(1) * 60L,
            )
        }
    }
}

object NumberRuleType {
    const val ALLOW = "ALLOW"
    const val BLOCK = "BLOCK"
}

object NumberMatchMode {
    const val EXACT = "EXACT"
    const val PREFIX = "PREFIX"
}

@Entity(
    tableName = "number_rule",
    indices = [
        Index(value = ["pattern", "rule_type", "match_mode"], unique = true),
        Index(value = ["rule_type"]),
    ],
)
data class NumberRule(
    @PrimaryKey(autoGenerate = true) val uid: Int = 0,
    @ColumnInfo(name = "pattern") val pattern: String,
    @ColumnInfo(name = "rule_type") val ruleType: String,
    @ColumnInfo(name = "match_mode") val matchMode: String,
    @ColumnInfo(name = "label") val label: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface NumberRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(rule: NumberRule)

    @Query("SELECT * FROM number_rule ORDER BY created_at DESC")
    fun selectAll(): List<NumberRule>

    @Query("SELECT * FROM number_rule WHERE rule_type = :ruleType ORDER BY created_at DESC")
    fun selectByType(ruleType: String): List<NumberRule>

    @Query("SELECT COUNT(*) FROM number_rule")
    fun countAll(): Int

    @Query("DELETE FROM number_rule WHERE uid = :uid")
    fun deleteById(uid: Int)

    @Query("DELETE FROM number_rule WHERE pattern = :pattern AND rule_type = :ruleType")
    fun deleteByPatternAndType(pattern: String, ruleType: String)

    @Query("DELETE FROM number_rule")
    fun deleteAll()
}

object ScreeningAction {
    const val BLOCKED = "BLOCKED"
    const val SILENCED = "SILENCED"
    const val ALLOWED = "ALLOWED"
}

object ScreeningReason {
    const val BLOCK_MODE = "BLOCK_MODE"
    const val SCHEDULE_BLOCK_ALL = "SCHEDULE_BLOCK_ALL"
    const val BLOCK_MODE_STARRED = "BLOCK_MODE_STARRED"
    const val BLOCK_MODE_WHITELIST = "BLOCK_MODE_WHITELIST"
    const val SIM_BLOCK = "SIM_BLOCK"
    const val SIM_ALLOW = "SIM_ALLOW"
    const val ALLOWLIST = "ALLOWLIST"
    const val BLACKLIST = "BLACKLIST"
    const val REGEX_ALLOW = "REGEX_ALLOW"
    const val REGEX_BLOCK = "REGEX_BLOCK"
    const val PRESET_95_LONG = "PRESET_95_LONG"
    const val PRESET_400_800 = "PRESET_400_800"
    const val PRESET_VIRTUAL_CARRIER = "PRESET_VIRTUAL_CARRIER"
    const val PRESET_OVERSEAS = "PRESET_OVERSEAS"
    const val EXTRA = "EXTRA"
    const val CONTACTS = "CONTACTS"
    const val CONTACTED = "CONTACTED"
    const val GROUPS = "GROUPS"
    const val REPEATED = "REPEATED"
    const val MESSAGES = "MESSAGES"
    const val UNKNOWN_DEFAULT = "UNKNOWN_DEFAULT"
}

@Entity(
    tableName = "screening_log",
    indices = [Index(value = ["timestamp"])],
)
data class ScreeningLog(
    @PrimaryKey(autoGenerate = true) val uid: Int = 0,
    @ColumnInfo(name = "phone_number") val phoneNumber: String,
    @ColumnInfo(name = "contact_name") val contactName: String? = null,
    @ColumnInfo(name = "timestamp") val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sim_slot") val simSlot: Int = 0,
    @ColumnInfo(name = "action") val action: String,
    @ColumnInfo(name = "reason_code") val reasonCode: String,
)

@Dao
interface ScreeningLogDao {
    companion object {
        const val MAX_ROWS = 200
    }

    @Insert
    fun insert(entry: ScreeningLog)

    @Query("SELECT * FROM screening_log ORDER BY timestamp DESC LIMIT :limit")
    fun selectRecent(limit: Int = MAX_ROWS): List<ScreeningLog>

    @Query("SELECT COUNT(*) FROM screening_log")
    fun countAll(): Int

    @Query("DELETE FROM screening_log WHERE uid = :uid")
    fun deleteById(uid: Int)

    @Query(
        """
        DELETE FROM screening_log
        WHERE uid NOT IN (
            SELECT uid FROM screening_log ORDER BY timestamp DESC LIMIT :keepCount
        )
        """
    )
    fun trimToRecent(keepCount: Int = MAX_ROWS)

    @Query("DELETE FROM screening_log")
    fun deleteAll()

    fun insertAndTrim(entry: ScreeningLog) {
        insert(entry)
        trimToRecent(MAX_ROWS)
    }
}
