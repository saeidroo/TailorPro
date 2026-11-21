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

data class TailorOrder(
    val id: Long,
    val customerId: Long?,
    val customerName: String,
    val garmentType: String,
    val description: String,
    val dueDate: String,
    val totalAmount: Long,
    val deposit: Long,
    val status: String,
    val notes: String,
    val createdAt: Long
) {
    val remaining: Long get() = (totalAmount - deposit).coerceAtLeast(0L)
}

class TailorDatabase(context: Context) : SQLiteOpenHelper(context, "tailorpro_local.db", null, 2) {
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
        createOrdersTable(db)
    }

    private fun createOrdersTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS orders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER,
                customer_name TEXT NOT NULL,
                garment_type TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                due_date TEXT NOT NULL DEFAULT '',
                total_amount INTEGER NOT NULL DEFAULT 0,
                deposit INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'ثبت‌شده',
                notes TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE SET NULL
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_orders_status ON orders(status, due_date)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createOrdersTable(db)
    }

    fun getCustomers(): List<TailorCustomer> {
        val result = mutableListOf<TailorCustomer>()
        readableDatabase.rawQuery(
            "SELECT id, first_name, last_name, phone, notes, created_at FROM customers ORDER BY last_name, first_name",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result += TailorCustomer(
                cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4), cursor.getLong(5)
            )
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
            put("bust", bust.trim()); put("waist", waist.trim()); put("hip", hip.trim())
            put("shoulder", shoulder.trim()); put("sleeve", sleeve.trim()); put("arm", arm.trim())
            put("neck", neck.trim()); put("dress_length", dressLength.trim()); put("notes", notes.trim())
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
            while (cursor.moveToNext()) result += TailorMeasurement(
                cursor.getLong(0), cursor.getLong(1), cursor.getLong(2),
                cursor.getString(3), cursor.getString(4), cursor.getString(5),
                cursor.getString(6), cursor.getString(7), cursor.getString(8),
                cursor.getString(9), cursor.getString(10), cursor.getString(11)
            )
        }
        return result
    }

    fun addOrder(
        customerId: Long?, customerName: String, garmentType: String, description: String,
        dueDate: String, totalAmount: Long, deposit: Long, notes: String
    ): Long {
        val values = ContentValues().apply {
            if (customerId == null) putNull("customer_id") else put("customer_id", customerId)
            put("customer_name", customerName.trim())
            put("garment_type", garmentType.trim())
            put("description", description.trim())
            put("due_date", dueDate.trim())
            put("total_amount", totalAmount)
            put("deposit", deposit)
            put("status", "ثبت‌شده")
            put("notes", notes.trim())
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("orders", null, values)
    }

    fun getOrders(): List<TailorOrder> {
        val result = mutableListOf<TailorOrder>()
        readableDatabase.rawQuery(
            """SELECT id, customer_id, customer_name, garment_type, description, due_date,
                total_amount, deposit, status, notes, created_at
                FROM orders ORDER BY CASE WHEN due_date = '' THEN 1 ELSE 0 END, due_date, created_at DESC""",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result += TailorOrder(
                cursor.getLong(0),
                if (cursor.isNull(1)) null else cursor.getLong(1),
                cursor.getString(2), cursor.getString(3), cursor.getString(4), cursor.getString(5),
                cursor.getLong(6), cursor.getLong(7), cursor.getString(8), cursor.getString(9), cursor.getLong(10)
            )
        }
        return result
    }

    fun updateOrderStatus(orderId: Long, status: String) {
        writableDatabase.update(
            "orders", ContentValues().apply { put("status", status) },
            "id = ?", arrayOf(orderId.toString())
        )
    }
}
