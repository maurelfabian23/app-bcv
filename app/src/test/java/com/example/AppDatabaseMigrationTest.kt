package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifica la migración 1 → 2: USDT Binance/OKX se fusionan en `USDT_P2P`, se descartan sus tasas e
 * historial estimados y las alertas del usuario se conservan.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseMigrationTest {

    private lateinit var helper: SupportSQLiteOpenHelper
    private lateinit var db: SupportSQLiteDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                // Subconjunto de columnas del esquema v1 (las que la migración toca).
                db.execSQL("CREATE TABLE rates (currencyId TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                db.execSQL(
                    "CREATE TABLE historical_rates (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "currencyId TEXT NOT NULL, priceVes REAL NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE alerts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "currencyId TEXT NOT NULL, currencyName TEXT NOT NULL, targetPrice REAL NOT NULL)"
                )
                db.execSQL("INSERT INTO rates VALUES ('USD_BCV', 'Dólar BCV'), ('USDT_BINANCE', 'USDT Binance'), ('USDT_OKX', 'USDT OKX')")
                db.execSQL("INSERT INTO historical_rates (currencyId, priceVes) VALUES ('USD_BCV', 100.0), ('USDT_BINANCE', 150.0), ('USDT_OKX', 149.0)")
                db.execSQL(
                    "INSERT INTO alerts (currencyId, currencyName, targetPrice) VALUES " +
                        "('USDT_BINANCE', 'USDT Binance (P2P)', 160.0), ('USDT_OKX', 'USDT OKX (P2P)', 155.0), ('USD_BCV', 'Dólar BCV', 120.0)"
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(null).callback(callback).build()
        )
        db = helper.writableDatabase
    }

    @After
    fun tearDown() {
        helper.close()
    }

    private fun count(sql: String): Int = db.query(sql).use { it.moveToFirst(); it.getInt(0) }

    @Test
    fun migrationDropsEstimatedUsdtRatesAndHistoryButKeepsOthers() {
        AppDatabase.MIGRATION_1_2.migrate(db)

        assertEquals(1, count("SELECT COUNT(*) FROM rates"))
        assertEquals(1, count("SELECT COUNT(*) FROM rates WHERE currencyId = 'USD_BCV'"))
        assertEquals(1, count("SELECT COUNT(*) FROM historical_rates"))
        assertEquals(1, count("SELECT COUNT(*) FROM historical_rates WHERE currencyId = 'USD_BCV'"))
    }

    @Test
    fun migrationKeepsUserAlertsPointingToUsdtP2p() {
        AppDatabase.MIGRATION_1_2.migrate(db)

        assertEquals(3, count("SELECT COUNT(*) FROM alerts"))
        assertEquals(2, count("SELECT COUNT(*) FROM alerts WHERE currencyId = 'USDT_P2P' AND currencyName = 'USDT P2P'"))
        assertEquals(1, count("SELECT COUNT(*) FROM alerts WHERE currencyId = 'USD_BCV'"))
    }
}
