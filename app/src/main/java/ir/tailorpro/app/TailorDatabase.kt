package ir.tailorpro.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class TailorCustomer(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val phone: String,
    val notes: String,
    val createdAt: Long
) {
    val fullName: String get() = "$firstName $lastName".trim()
}

data class TailorMeasurement(
    val id: Long,
    val customerId: Long,
    val measuredAt: Long,
    val bust: String,
    val waist: String,
    val hip: String,
    val shoulder: String,
    val sleeve: String,
    val arm: String,
    val neck: String,
    val dressLength: String,
    val notes: String
)

class TailorDatabase(context: Context) : SQLiteOpenHelper(context, "tailorpro_local.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE customers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                first_name TEXT NOT NULL,
                last_name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT '',
                notes TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE measurements (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                measured_at INTEGER NOT NULL,
                bust TEXT NOT NULL DEFAULT '',
                waist TEXT NOT NULL DEFAULT '',
                hip TEXT NOT NULL DEFAULT '',
                shoulder TEXT NOT NULL DEFAULT '',
                sleeve TEXT NOT NULL DEFAULT '',
                arm TEXT NOT NULL DEFAULT '',
                neck TEXT NOT NULL DEFAULT '',
                dress_length TEXT NOT NULL DEFAULT '',
                notes TEXT NOT NULL DEFAULT '',
                FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE CASCADE
            )"""
        )
        db.execSQL("CREATE INDEX index_measurements_customer ON measurements(customer_id, measured_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun getCustomers(): List<TailorCustomer> {
        val result = mutableListOf<TailorCustomer>()
        readableDatabase.rawQuery(
            "SELECT id, first_name, last_name, phone, notes, created_at FROM customers ORDER BY last_name, first_name",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += TailorCustomer(
                    cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                    cursor.getString(3), cursor.getString(4), cursor.getLong(5)
                )
            }
        }
        return result
    }

    fun addCustomer(firstName: String, lastName: String, phone: String, notes: String): Long {
        val values = ContentValues().apply {
            put("first_name", firstName.trim())
            put("last_name", lastName.trim())
            put("phone", phone.trim())
            put("notes", notes.trim())
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("customers", null, values)
    }

    fun getCustomer(id: Long): TailorCustomer? {
        readableDatabase.rawQuery(
            "SELECT id, first_name, last_name, phone, notes, created_at FROM customers WHERE id = ?",
            arrayOf(id.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return TailorCustomer(
                cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4), cursor.getLong(5)
            )
        }
    }

    fun addMeasurement(
        customerId: Long, bust: String, waist: String, hip: String, shoulder: String,
        sleeve: String, arm: String, neck: String, dressLength: String, notes: String
    ): Long {
        val values = ContentValues().apply {
            put("customer_id", customerId)
            put("measured_at", System.currentTimeMillis())
            put("bust", bust.trim())
            put("waist", waist.trim())
            put("hip", hip.trim())
            put("shoulder", shoulder.trim())
            put("sleeve", sleeve.trim())
            put("arm", arm.trim())
            put("neck", neck.trim())
            put("dress_length", dressLength.trim())
            put("notes", notes.trim())
        }
        return writableDatabase.insertOrThrow("measurements", null, values)
    }

    fun getMeasurements(customerId: Long): List<TailorMeasurement> {
        val result = mutableListOf<TailorMeasurement>()
        readableDatabase.rawQuery(
            """SELECT id, customer_id, measured_at, bust, waist, hip, shoulder,
                sleeve, arm, neck, dress_length, notes
                FROM measurements WHERE customer_id = ? ORDER BY measured_at DESC""",
            arrayOf(customerId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += TailorMeasurement(
                    cursor.getLong(0), cursor.getLong(1), cursor.getLong(2),
                    cursor.getString(3), cursor.getString(4), cursor.getString(5),
                    cursor.getString(6), cursor.getString(7), cursor.getString(8),
                    cursor.getString(9), cursor.getString(10), cursor.getString(11)
                )
            }
        }
        return result
    }
}
