package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class,
        WalletEntity::class,
        CountryLimitEntity::class,
        LeagueEntity::class,
        MatchEntity::class,
        OddLookupEntity::class,
        BetEntity::class,
        TransactionEntity::class,
        BookingCodeEntity::class,
        BonusCampaignEntity::class,
        BonusClaimEntity::class,
        AviatorRoundEntity::class,
        CasinoGameEntity::class,
        PromotionEntity::class,
        SiteSettingsEntity::class,
        WinningShareEntity::class,
        AgentProfileEntity::class,
        ResponsibleLimitEntity::class,
        AppNotificationEntity::class,
        FreeBetVoucherEntity::class,
        CasinoPlayEntity::class,
        VirtualBetEntity::class,
        BlackjackRoundEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class WinPariDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun walletDao(): WalletDao
    abstract fun catalogDao(): CatalogDao
    abstract fun bettingDao(): BettingDao

    companion object {
        @Volatile
        private var INSTANCE: WinPariDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bets ADD COLUMN freeBetAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS free_bet_vouchers (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        amount REAL NOT NULL,
                        minLegs INTEGER NOT NULL,
                        minOdds REAL NOT NULL,
                        status TEXT NOT NULL,
                        expiresAt TEXT NOT NULL,
                        createdAt TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_free_bet_vouchers_userId ON free_bet_vouchers (userId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS casino_plays (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        gameId TEXT NOT NULL,
                        gameTitle TEXT NOT NULL,
                        gameKind TEXT NOT NULL,
                        stake REAL NOT NULL,
                        payout REAL NOT NULL,
                        multiplier REAL NOT NULL,
                        outcomeSummary TEXT NOT NULL,
                        createdAt TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_casino_plays_userId_createdAt ON casino_plays (userId, createdAt)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS virtual_bets (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        roundNumber INTEGER NOT NULL,
                        matchLabel TEXT NOT NULL,
                        pickLabel TEXT NOT NULL,
                        odds REAL NOT NULL,
                        stake REAL NOT NULL,
                        payout REAL NOT NULL,
                        status TEXT NOT NULL,
                        createdAt TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_virtual_bets_userId_createdAt ON virtual_bets (userId, createdAt)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bets ADD COLUMN verificationCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bets ADD COLUMN countryPrefix TEXT NOT NULL DEFAULT 'TZ'")
                db.execSQL(
                    """
                    UPDATE bets
                    SET verificationCode = 'TZ' || UPPER(SUBSTR(REPLACE(id, '-', '') || 'ABCDEFGH2345', 1, 11))
                    WHERE verificationCode = ''
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bets_verificationCode ON bets (verificationCode)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS blackjack_rounds (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        stake REAL NOT NULL,
                        status TEXT NOT NULL,
                        playerCardsJson TEXT NOT NULL,
                        dealerCardsJson TEXT NOT NULL,
                        deckJson TEXT NOT NULL,
                        payout REAL NOT NULL,
                        createdAt TEXT NOT NULL,
                        settledAt TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_blackjack_rounds_userId_createdAt ON blackjack_rounds (userId, createdAt)")
                db.execSQL("UPDATE casino_games SET gameUrl = NULL WHERE id = 'cg-jetx'")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE aviator_rounds ADD COLUMN gameId TEXT NOT NULL DEFAULT 'cg-aviator'")
                db.execSQL("ALTER TABLE aviator_rounds ADD COLUMN gameTitle TEXT NOT NULL DEFAULT 'Aviator'")
            }
        }

        fun getInstance(context: Context): WinPariDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WinPariDatabase::class.java,
                    "winpari_local.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
