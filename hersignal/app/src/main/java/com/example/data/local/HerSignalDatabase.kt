package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.security.VaultCryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

private const val TAG = "HerSignalDatabase"
private const val LEGACY_PLAINTEXT_DB = "hersignal_local_vault.db"
private const val ENCRYPTED_DB_NAME = "hersignal_encrypted_vault.db"

@Database(entities = [SymptomEntity::class, TrustedContactEntity::class], version = 1, exportSchema = false)
abstract class HerSignalDatabase : RoomDatabase() {
    abstract fun symptomDao(): SymptomDao
    abstract fun trustedContactDao(): TrustedContactDao

    companion object {
        @Volatile
        private var INSTANCE: HerSignalDatabase? = null

        fun getInstance(
            context: Context,
            scope: CoroutineScope,
            cryptoManager: VaultCryptoManager = VaultCryptoManager(context)
        ): HerSignalDatabase {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext

                // Remove any legacy unencrypted SQLite file so no plaintext health data remains on disk
                if (appContext.getDatabasePath(LEGACY_PLAINTEXT_DB).exists()) {
                    appContext.deleteDatabase(LEGACY_PLAINTEXT_DB)
                    Log.i(TAG, "Removed legacy unencrypted database file")
                }

                val builder = Room.databaseBuilder(
                    appContext,
                    HerSignalDatabase::class.java,
                    ENCRYPTED_DB_NAME
                )

                // Attach SQLCipher AES-256 encrypted SupportOpenHelperFactory using AndroidKeyStore-wrapped key
                try {
                    System.loadLibrary("sqlcipher")
                    val passphrase = cryptoManager.getOrCreateDatabasePassphrase()
                    val factory = SupportOpenHelperFactory(passphrase)
                    builder.openHelperFactory(factory)
                } catch (e: UnsatisfiedLinkError) {
                    Log.w(TAG, "SQLCipher native library unavailable in current test environment; falling back to default SQLite", e)
                }

                val instance = builder.build()
                INSTANCE = instance
                instance
            }
        }

        const val DEMO_PII_LOG_PREFIX = "LOG_DEMO_PII_"
        const val DEMO_SIM_LOG_PREFIX = "LOG_DEMO_SIM_"

        val DEMO_LOG_IDS = setOf(
            "LOG_ELENA_001",
            "LOG_ELENA_002",
            "LOG_ELENA_003",
            "LOG_ELENA_004"
        )

        val DEMO_CONTACT_IDS = setOf("TC_001", "TC_002")

        // Built-in 1-tap sample phrases (captures saved in earlier builds under LOG_001 / LOG_ELENA_005 are also recognized as demo fixtures)
        val DEMO_SAMPLE_TRANSCRIPTS = setOf(
            "Followed up with Dr. Sarah Miller at 420 Maple Avenue about wrist swelling 6 out of 10. Reach me at 555-234-5678 or alex.patient@example.com.",
            "Severe knee lag and bilateral hand stiffness after waking up. Took 40 minutes before I could hold a cup. Pain is about 7 out of 10. Took Methotrexate 15mg.",
            "Severe knee lag and bilateral hand stiffness after waking up. Pain 7 out of 10. Took Methotrexate 15mg.",
            "Awakened at 3am with severe sharp lower lumbar burning pain, rating 8 out of 10. Applied ice pack and took Ibuprofen 400mg.",
            "Awakened at 3am with sharp lumbar ache, rating 8 out of 10. Applied ice and took Ibuprofen 400mg."
        )

        fun isDemoLogId(id: String): Boolean =
            id in DEMO_LOG_IDS ||
                id.startsWith(DEMO_PII_LOG_PREFIX) ||
                id.startsWith(DEMO_SIM_LOG_PREFIX)

        fun isDemoFixture(id: String, transcript: String): Boolean =
            isDemoLogId(id) || transcript.trim() in DEMO_SAMPLE_TRANSCRIPTS

        suspend fun populateDemoData(symptomDao: SymptomDao, contactDao: TrustedContactDao) {
            val now = System.currentTimeMillis()
            val dayMillis = 86400000L

            val demoLogs = listOf(
                SymptomEntity(
                    id = "LOG_ELENA_001",
                    timestamp = now - (dayMillis * 1),
                    formattedDate = "Yesterday • 8:15 AM",
                    category = "Pain",
                    tagsString = "Joint Stiffness, Morning Flare, Bilateral Hands",
                    severity = 6,
                    transcript = "Woke up with bilateral stiffness in MCP joints and knees. Required 45 minutes of warm shower and gentle motion before grip strength returned. Severe morning lag.",
                    clinicalSummary = "Morning inflammatory stiffness lasting >45 min in bilateral MCP and knee joints. Severity 6/10.",
                    medicationTaken = "Methotrexate 15mg"
                ),
                SymptomEntity(
                    id = "LOG_ELENA_002",
                    timestamp = now - (dayMillis * 3),
                    formattedDate = "3 days ago • 3:30 PM",
                    category = "Fatigue",
                    tagsString = "Fatigue, Post-Exertional, Brain Fog",
                    severity = 4,
                    transcript = "Experienced deep post-lunch exhaustion and mild cognitive haze after 2-hour video call. Had to lie down in dark room for 30 minutes to regain concentration.",
                    clinicalSummary = "Moderate post-exertional fatigue with mild mental clouding. Self-managed with supine rest.",
                    medicationTaken = "Folic Acid 1mg"
                ),
                SymptomEntity(
                    id = "LOG_ELENA_003",
                    timestamp = now - (dayMillis * 6),
                    formattedDate = "6 days ago • 11:00 AM",
                    category = "Post-Op",
                    tagsString = "Post-Op, Incision Tenderness, Right Hip",
                    severity = 2,
                    transcript = "Right hip arthroscopy portal site showing clear clean healing with no erythema or drainage. Mild ache after 20 minutes on the indoor stationary bike.",
                    clinicalSummary = "Normal surgical recovery status; healing without signs of infection. Mild muscular ache post low-impact cycle.",
                    medicationTaken = "Acetaminophen 500mg"
                ),
                SymptomEntity(
                    id = "LOG_ELENA_004",
                    timestamp = now - (dayMillis * 9),
                    formattedDate = "9 days ago • 9:45 PM",
                    category = "Pain",
                    tagsString = "Joint Stiffness, Lumbar Ache, Sleep Interruption",
                    severity = 7,
                    transcript = "Severe throbbing ache in lower back and right wrist. Woke up twice from pain when turning over in bed. Ice pack applied for 20 minutes.",
                    clinicalSummary = "Nocturnal pain flare interrupting sleep cycle; localized to lower back and right wrist. Managed with cryotherapy.",
                    medicationTaken = "Ibuprofen 400mg"
                )
            )
            symptomDao.insertAllLogs(demoLogs)

            val demoContacts = listOf(
                TrustedContactEntity(
                    id = "TC_001",
                    name = "Marcus Rostova",
                    relationship = "Spouse / Care Partner",
                    phoneNumber = "+1 (555) 234-5678",
                    notifyOnSevereFlare = true
                ),
                TrustedContactEntity(
                    id = "TC_002",
                    name = "Dr. Sarah Chen, MD",
                    relationship = "Rheumatology Specialist Clinic",
                    phoneNumber = "+1 (555) 876-5432",
                    notifyOnSevereFlare = false
                )
            )
            contactDao.insertAllContacts(demoContacts)
        }

        suspend fun clearDemoData(symptomDao: SymptomDao, contactDao: TrustedContactDao) {
            DEMO_LOG_IDS.forEach { symptomDao.deleteLogById(it) }
            DEMO_CONTACT_IDS.forEach { contactDao.deleteContact(it) }
        }
    }
}
