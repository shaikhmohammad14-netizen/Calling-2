package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.BlockedRuleEntity
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.CallerLookupCacheEntity
import com.example.data.model.ContactEntity
import com.example.data.model.FavoriteChannel
import com.example.data.model.NumberTagEntity
import com.example.data.model.SpamCategory
import com.example.data.model.SpamLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        ContactEntity::class,
        CallRecordEntity::class,
        BlockedRuleEntity::class,
        SpamLogEntity::class,
        CallerLookupCacheEntity::class,
        NumberTagEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class ICallDatabase : RoomDatabase() {
    abstract fun iCallDao(): ICallDao

    companion object {
        @Volatile
        private var INSTANCE: ICallDatabase? = null

        fun getInstance(context: Context): ICallDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): ICallDatabase {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val MIGRATION_2_3 = object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `number_tags` (
                            `normalizedNumber` TEXT NOT NULL,
                            `rawNumber` TEXT NOT NULL,
                            `tagLabel` TEXT NOT NULL,
                            `note` TEXT NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`normalizedNumber`)
                        )
                        """.trimIndent()
                    )
                }
            }
            return Room.databaseBuilder(
                appContext,
                ICallDatabase::class.java,
                "icall27_database"
            )
                .addMigrations(MIGRATION_2_3)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        scope.launch {
                            INSTANCE?.let { database ->
                                seedInitialData(database.iCallDao())
                            }
                        }
                    }
                })
                .build()
        }

        private suspend fun seedInitialData(dao: ICallDao) {
            val now = System.currentTimeMillis()
            val starterContacts = listOf(
                ContactEntity(
                    firstName = "Alex",
                    lastName = "Morgan",
                    phoneNumber = "+1 (415) 890-4120",
                    label = "iPhone",
                    company = "Cupertino Design Lab",
                    jobTitle = "Principal Designer",
                    email = "alex.morgan@icloud.com",
                    address = "101 Infinite Loop, Cupertino, CA",
                    avatarGradientIndex = 0,
                    isMyCard = true,
                ),
                ContactEntity(
                    firstName = "Clara",
                    lastName = "Vance",
                    phoneNumber = "+1 (415) 602-8814",
                    label = "Mobile",
                    company = "Atelier Studio",
                    jobTitle = "Creative Director",
                    email = "clara@atelier.co",
                    website = "https://atelier.co",
                    birthday = "May 14",
                    notes = "Prefers afternoon check-ins",
                    avatarGradientIndex = 1,
                    isFavorite = true,
                    favoriteOrder = 0,
                    speedDialDigit = 2,
                    favoriteChannel = FavoriteChannel.CALL.name,
                ),
                ContactEntity(
                    firstName = "Daniel",
                    lastName = "Park",
                    phoneNumber = "+1 (650) 419-2307",
                    label = "Work",
                    company = "Northstar Systems",
                    jobTitle = "Staff Engineer",
                    email = "dpark@northstar.io",
                    avatarGradientIndex = 0,
                    isFavorite = true,
                    favoriteOrder = 1,
                    speedDialDigit = 3,
                    favoriteChannel = FavoriteChannel.VIDEO.name,
                ),
                ContactEntity(
                    firstName = "Elena",
                    lastName = "Rostova",
                    phoneNumber = "+1 (212) 555-0194",
                    label = "iPhone",
                    company = "Horizon Press",
                    jobTitle = "Managing Editor",
                    email = "elena@horizonpress.org",
                    avatarGradientIndex = 2,
                    isFavorite = true,
                    favoriteOrder = 2,
                    speedDialDigit = 4,
                    favoriteChannel = FavoriteChannel.CALL.name,
                ),
                ContactEntity(
                    firstName = "Julian",
                    lastName = "Mercer",
                    phoneNumber = "+1 (310) 748-1920",
                    label = "Mobile",
                    company = "Pacific Sound",
                    jobTitle = "Audio Producer",
                    email = "julian@pacificsound.fm",
                    avatarGradientIndex = 3,
                    isFavorite = true,
                    favoriteOrder = 3,
                    favoriteChannel = FavoriteChannel.CALL.name,
                ),
                ContactEntity(
                    firstName = "Maya",
                    lastName = "Lin",
                    phoneNumber = "+1 (206) 831-7704",
                    label = "Mobile",
                    company = "Cascade Architecture",
                    email = "maya.lin@cascade.studio",
                    avatarGradientIndex = 4,
                    isFavorite = false,
                ),
                ContactEntity(
                    firstName = "Noah",
                    lastName = "Sterling",
                    phoneNumber = "+1 (646) 392-5108",
                    label = "Work",
                    company = "Aperture Ventures",
                    email = "noah@aperturevc.com",
                    avatarGradientIndex = 5,
                    isFavorite = false,
                ),
                ContactEntity(
                    firstName = "Sofia",
                    lastName = "Alvarez",
                    phoneNumber = "+1 (305) 774-6621",
                    label = "Mobile",
                    company = "Solstice Creative",
                    email = "sofia@solstice.design",
                    avatarGradientIndex = 1,
                    isFavorite = false,
                ),
                ContactEntity(
                    firstName = "Theo",
                    lastName = "Keller",
                    phoneNumber = "+1 (512) 904-3319",
                    label = "Home",
                    company = "Lumen Acoustics",
                    email = "theo@lumenacoustics.com",
                    avatarGradientIndex = 2,
                    isFavorite = false,
                ),
            )
            dao.insertContacts(starterContacts)

            val seededContacts = dao.getAllContactsSnapshot()
            fun idFor(first: String): Long? = seededContacts.firstOrNull { it.firstName == first }?.id

            val starterRecents = listOf(
                CallRecordEntity(
                    contactId = idFor("Clara"),
                    displayName = "Clara Vance",
                    phoneNumber = "+1 (415) 602-8814",
                    direction = CallDirection.INCOMING.name,
                    durationSeconds = 412,
                    timestamp = now - 14 * 60_000L,
                    locationLabel = "San Francisco, CA",
                    simSlot = 0,
                    note = "Reviewed Q4 launch timeline",
                ),
                CallRecordEntity(
                    contactId = idFor("Daniel"),
                    displayName = "Daniel Park",
                    phoneNumber = "+1 (650) 419-2307",
                    direction = CallDirection.MISSED.name,
                    durationSeconds = 0,
                    timestamp = now - 58 * 60_000L,
                    locationLabel = "Palo Alto, CA",
                    simSlot = 0,
                ),
                CallRecordEntity(
                    contactId = idFor("Daniel"),
                    displayName = "Daniel Park",
                    phoneNumber = "+1 (650) 419-2307",
                    direction = CallDirection.MISSED.name,
                    durationSeconds = 0,
                    timestamp = now - 62 * 60_000L,
                    locationLabel = "Palo Alto, CA",
                    simSlot = 0,
                ),
                CallRecordEntity(
                    contactId = idFor("Elena"),
                    displayName = "Elena Rostova",
                    phoneNumber = "+1 (212) 555-0194",
                    direction = CallDirection.OUTGOING.name,
                    durationSeconds = 185,
                    timestamp = now - 3 * 3_600_000L,
                    locationLabel = "New York, NY",
                    simSlot = 1,
                ),
                CallRecordEntity(
                    contactId = null,
                    displayName = "+1 (800) 555-0199",
                    phoneNumber = "+1 (800) 555-0199",
                    direction = CallDirection.SCREENED.name,
                    durationSeconds = 0,
                    timestamp = now - 7 * 3_600_000L,
                    locationLabel = "Toll-Free",
                    simSlot = 0,
                    spamScore = 82,
                    spamReason = "Toll-free telemarketing pattern",
                ),
                CallRecordEntity(
                    contactId = idFor("Julian"),
                    displayName = "Julian Mercer",
                    phoneNumber = "+1 (310) 748-1920",
                    direction = CallDirection.OUTGOING.name,
                    durationSeconds = 628,
                    timestamp = now - 26 * 3_600_000L,
                    locationLabel = "Los Angeles, CA",
                    simSlot = 0,
                ),
                CallRecordEntity(
                    contactId = idFor("Maya"),
                    displayName = "Maya Lin",
                    phoneNumber = "+1 (206) 831-7704",
                    direction = CallDirection.INCOMING.name,
                    durationSeconds = 94,
                    timestamp = now - 49 * 3_600_000L,
                    locationLabel = "Seattle, WA",
                    simSlot = 0,
                ),
            )
            dao.insertCallRecords(starterRecents)

            dao.insertBlockedRule(
                BlockedRuleEntity(
                    pattern = "140*",
                    label = "Telemarketing Prefix",
                    reason = "Wildcard promotional prefix",
                    isPattern = true,
                )
            )
            dao.insertSpamLog(
                SpamLogEntity(
                    phoneNumber = "+1 (800) 555-0199",
                    callerLabel = "Automated Survey",
                    category = SpamCategory.ROBOCALL.name,
                    score = 82,
                    source = "Heuristic",
                    timestamp = now - 7 * 3_600_000L,
                )
            )
        }
    }
}
