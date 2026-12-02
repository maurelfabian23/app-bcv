package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RateEntity::class,
        HistoricalRateEntity::class,
        AlertEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rateDao(): RateDao
    abstract fun alertDao(): AlertDao

    companion object {
        /**
         * v1 → v2: USDT Binance y OKX (estimados con un diferencial inventado) se fusionan en una única
         * referencia `USDT_P2P`. Se descartan sus tasas e historial (se vuelven a descargar con datos reales)
         * y las alertas del usuario se conservan apuntando a la nueva moneda.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM rates WHERE currencyId IN ('USDT_BINANCE', 'USDT_OKX')")
                db.execSQL("DELETE FROM historical_rates WHERE currencyId IN ('USDT_BINANCE', 'USDT_OKX')")
                db.execSQL(
                    "UPDATE alerts SET currencyId = 'USDT_P2P', currencyName = 'USDT P2P' " +
                        "WHERE currencyId IN ('USDT_BINANCE', 'USDT_OKX')"
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "monitor_bcv_database.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
