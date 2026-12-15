package ir.tailorpro.app

import android.content.ContentValues
import android.content.Context
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteOpenHelper
import org.json.JSONObject

internal fun parseMeasurementCentimeters(raw: String?): Double? {
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim()
    // جداکننده هزارگان و فاصله داخلی پذیرفته نمی‌شود؛ حذف بی‌صدای آن‌ها
    // می‌تواند اندازه‌ای مثل «۹٬۲» را به عدد اشتباه ۹۲ تبدیل کند.
    if (trimmed.any { char -> !char.isDigit() && char !in setOf('.', '٫', ',') }) return null

    val normalized = buildString {
        trimmed.forEach { char ->
            when (char) {
                in '۰'..'۹' -> append(('0'.code + (char.code - '۰'.code)).toChar())
                in '٠'..'٩' -> append(('0'.code + (char.code - '٠'.code)).toChar())
                '٫', ',' -> append('.')
                else -> if (char.isDigit() || char == '.') append(char)
            }
        }
    }
    if (normalized.isEmpty() || normalized.count { it == '.' } > 1) return null
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 && it <= 500.0 }
}

data class TailorCustomer(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val phone: String,
    val notes: String,
    val createdAt: Long,
    val photoPath: String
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
    val notes: String,
    val measurementValuesJson: String = "{}"
) {
    fun detailedValues(): Map<GarmentMeasurementKey, Double> {
        val json = runCatching { JSONObject(measurementValuesJson) }.getOrNull() ?: JSONObject()
        val legacyValues = mapOf(
            GarmentMeasurementKey.BUST to bust,
            GarmentMeasurementKey.WAIST to waist,
            GarmentMeasurementKey.HIP to hip,
            GarmentMeasurementKey.SHOULDER to shoulder,
            GarmentMeasurementKey.SLEEVE_LENGTH to sleeve,
            GarmentMeasurementKey.UPPER_ARM to arm,
            GarmentMeasurementKey.NECK to neck,
            GarmentMeasurementKey.DRESS_LENGTH to dressLength
        )
        return GarmentMeasurementKey.entries.mapNotNull { key ->
            // مقدار JSON فقط وقتی بر ستون قدیمی اولویت دارد که واقعاً معتبر باشد.
            // JSON ناقص یا خراب نباید یک مقدار سالمِ ثبت‌شده در ستون قدیمی را پنهان کند.
            val jsonValue = if (json.has(key.name)) {
                // فقط مقدار عددی واقعی JSON پذیرفته می‌شود؛ optDouble رشته عددی
                // را هم تبدیل می‌کند و می‌تواند داده با نوع اشتباه را معتبر جلوه دهد.
                (json.opt(key.name) as? Number)?.toDouble()?.takeIf {
                    it.isFinite() && it > 0.0 && it <= 500.0
                }
            } else {
                null
            }
            val value = jsonValue ?: parseMeasurementCentimeters(legacyValues[key])
                ?.takeIf { it.isFinite() && it > 0.0 && it <= 500.0 }
            if (value != null) key to value else null
        }.toMap()
    }
}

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

data class TailorPayment(
    val id: Long, val orderId: Long?, val customerId: Long?, val customerName: String,
    val amount: Long, val paidAt: Long, val method: String, val notes: String
)

data class TailorExpense(
    val id: Long, val category: String, val amount: Long, val expenseDate: String,
    val notes: String, val createdAt: Long
)

enum class PatternDocumentStatus { DRAFT, FINAL }

data class TailorPatternRecord(
    val id: String, val customerId: Long, val garmentId: String, val garmentCategory: String,
    val garmentName: String, val sourceJson: String, val revision: Int,
    val status: PatternDocumentStatus, val createdAt: Long, val updatedAt: Long, val finalizedAt: Long?
)

class TailorDatabase(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    DatabaseKeyManager.getOrCreatePassphrase(context),
    null,
    DATABASE_VERSION,
    0,
    null,
    null,
    false
) {
    companion object {
        private const val DATABASE_NAME = "tailorpro_secure.db"
        private const val LEGACY_DATABASE_NAME = "tailorpro_local.db"
        private const val DATABASE_VERSION = 7
    }

    private val appContext = context.applicationContext

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        val legacyFile = java.io.File(db.path).parentFile?.resolve(LEGACY_DATABASE_NAME)
            ?: throw IllegalStateException("مسیر دیتابیس در دسترس نیست.")
        if (legacyFile.exists()) {
            check(legacyFile.length() > 0L) {
                "فایل دیتابیس قبلی خالی است؛ برای جلوگیری از حذف اطلاعات، دیتابیس جدید ساخته نشد."
            }
            migratePlaintextDatabase(db, legacyFile)
            return
        }
        createCurrentSchema(db)
    }

    private fun createCurrentSchema(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE customers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                first_name TEXT NOT NULL,
                last_name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT '',
                notes TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                photo_path TEXT NOT NULL DEFAULT ''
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
                measurement_values TEXT NOT NULL DEFAULT '{}',
                FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE CASCADE
            )"""
        )
        db.execSQL("CREATE INDEX index_measurements_customer ON measurements(customer_id, measured_at DESC)")
        createMeasurementSessionTables(db)
        createOrdersTable(db)
        createFinanceTables(db)
        createPatternDocumentsTable(db)
    }

    private fun migratePlaintextDatabase(db: SQLiteDatabase, legacyFile: java.io.File) {
        val escapedPath = legacyFile.absolutePath.replace("'", "''")
        db.execSQL("ATTACH DATABASE '$escapedPath' AS legacy KEY ''")
        val sourceVersion = try {
            val version = db.rawQuery("PRAGMA legacy.user_version", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
            require(version in 1..DATABASE_VERSION) {
                "نسخه دیتابیس قبلی پشتیبانی نمی‌شود؛ فایل اصلی حفظ شده است."
            }
            val sourceCounts = listOf("customers", "measurements", "orders", "payments", "expenses", "pattern_documents")
                .mapNotNull { table ->
                    val exists = db.rawQuery(
                        "SELECT 1 FROM legacy.sqlite_master WHERE type = 'table' AND name = ?",
                        arrayOf(table)
                    ).use { it.moveToFirst() }
                    if (!exists) null else table to db.rawQuery(
                        "SELECT COUNT(*) FROM legacy.$table", null
                    ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
                }.toMap()
            db.rawQuery("SELECT sqlcipher_export('main', 'legacy')", null).use { cursor ->
                check(cursor.moveToFirst()) { "انتقال دیتابیس قدیمی ناموفق بود." }
            }
            if (version < DATABASE_VERSION) onUpgrade(db, version, DATABASE_VERSION)
            sourceCounts.forEach { (table, expectedCount) ->
                val actualCount = db.rawQuery(
                    "SELECT COUNT(*) FROM main.$table", null
                ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else -1L }
                check(actualCount == expectedCount) {
                    "تعداد رکوردهای جدول $table پس از انتقال یکسان نیست؛ فایل اصلی حفظ شد."
                }
            }
            version
        } finally {
            runCatching { db.execSQL("DETACH DATABASE legacy") }
        }
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        val integrity = db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else ""
        }
        check(integrity.equals("ok", ignoreCase = true)) {
            "بررسی سلامت دیتابیس رمزگذاری‌شده موفق نبود."
        }
        val hasCustomersTable = db.rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'customers'",
            null
        ).use { it.moveToFirst() }
        check(hasCustomersTable) { "ساختار دیتابیس کامل نیست؛ فایل قدیمی حذف نشد." }

        val legacyFile = appContext.getDatabasePath(LEGACY_DATABASE_NAME)
        if (legacyFile.exists()) {
            val escapedPath = legacyFile.absolutePath.replace("'", "''")
            db.execSQL("ATTACH DATABASE '$escapedPath' AS legacy KEY ''")
            try {
                listOf("customers", "measurements", "orders", "payments", "expenses", "pattern_documents")
                    .forEach { table ->
                        val exists = db.rawQuery(
                            "SELECT 1 FROM legacy.sqlite_master WHERE type = 'table' AND name = ?",
                            arrayOf(table)
                        ).use { it.moveToFirst() }
                        if (exists) {
                            val oldCount = db.rawQuery(
                                "SELECT COUNT(*) FROM legacy.$table", null
                            ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else -1L }
                            val newCount = db.rawQuery(
                                "SELECT COUNT(*) FROM main.$table", null
                            ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else -1L }
                            check(oldCount == newCount) {
                                "تطبیق اطلاعات جدول $table کامل نیست؛ فایل اصلی حفظ شد."
                            }
                        }
                    }
            } finally {
                db.execSQL("DETACH DATABASE legacy")
            }
            check(appContext.deleteDatabase(LEGACY_DATABASE_NAME)) {
                "دیتابیس رمزگذاری شد، اما پاک‌سازی نسخهٔ بدون رمز انجام نشد."
            }
        }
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

    private fun createFinanceTables(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS payments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                order_id INTEGER,
                customer_id INTEGER,
                customer_name TEXT NOT NULL DEFAULT '',
                amount INTEGER NOT NULL,
                paid_at INTEGER NOT NULL,
                method TEXT NOT NULL DEFAULT 'نقدی',
                notes TEXT NOT NULL DEFAULT '',
                FOREIGN KEY(order_id) REFERENCES orders(id) ON DELETE SET NULL,
                FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE SET NULL
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_order ON payments(order_id, paid_at DESC)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS expenses (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                amount INTEGER NOT NULL,
                expense_date TEXT NOT NULL DEFAULT '',
                notes TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_date ON expenses(created_at DESC)")
    }

    private fun createPatternDocumentsTable(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS pattern_documents (" +
            "id TEXT PRIMARY KEY NOT NULL, customer_id INTEGER NOT NULL, garment_id TEXT NOT NULL, " +
            "garment_category TEXT NOT NULL, garment_name TEXT NOT NULL, source_json TEXT NOT NULL, " +
            "revision INTEGER NOT NULL DEFAULT 1, " +
            "status TEXT NOT NULL DEFAULT 'DRAFT' CHECK(status IN ('DRAFT', 'FINAL')), " +
            "created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, finalized_at INTEGER, " +
            "FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_pattern_documents_customer ON pattern_documents(customer_id, updated_at DESC)")
    }


    /**
     * جلسه و مشاهده‌ها جدا از snapshot قدیمی اندازه‌ها ذخیره می‌شوند.
     * legacy_measurement_id فقط برای سازگاری صفحه‌های قدیمی ویرایش/نمایش است.
     */
    private fun createMeasurementSessionTables(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS measurement_sessions (
                session_id TEXT PRIMARY KEY NOT NULL,
                customer_id INTEGER NOT NULL,
                legacy_measurement_id INTEGER UNIQUE,
                captured_at INTEGER NOT NULL,
                schema_version INTEGER NOT NULL,
                method TEXT NOT NULL,
                conditions TEXT NOT NULL DEFAULT '',
                operator_id TEXT,
                posture TEXT NOT NULL,
                status TEXT NOT NULL,
                FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE CASCADE,
                FOREIGN KEY(legacy_measurement_id) REFERENCES measurements(id) ON DELETE SET NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS measurement_observations (
                observation_id TEXT PRIMARY KEY NOT NULL,
                session_id TEXT NOT NULL,
                measurement_key TEXT NOT NULL,
                value_cm REAL NOT NULL,
                side TEXT,
                start_landmark_id TEXT,
                end_landmark_id TEXT,
                technique_id TEXT,
                origin TEXT NOT NULL,
                correction_note TEXT,
                UNIQUE(session_id, measurement_key),
                FOREIGN KEY(session_id) REFERENCES measurement_sessions(session_id) ON DELETE CASCADE
            )"""
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_measurement_sessions_customer " +
                "ON measurement_sessions(customer_id, captured_at DESC, session_id)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_measurement_observations_session " +
                "ON measurement_observations(session_id, measurement_key)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createOrdersTable(db)
        if (oldVersion < 3) {
            createFinanceTables(db)
            db.execSQL(
                """INSERT INTO payments(order_id, customer_id, customer_name, amount, paid_at, method, notes)
                   SELECT id, customer_id, customer_name, deposit, created_at, 'ثبت اولیه', 'انتقال بیعانه ثبت‌شده از نسخه قبلی'
                   FROM orders WHERE deposit > 0"""
            )
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE customers ADD COLUMN photo_path TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE measurements ADD COLUMN measurement_values TEXT NOT NULL DEFAULT '{}'")
            migrateLegacyMeasurementValues(db)
        }
        if (oldVersion < 6) createPatternDocumentsTable(db)
        if (oldVersion < 7) createMeasurementSessionTables(db)
    }

    /** انتقال مقادیر قدیمی به ساختار توسعه‌یافته بدون حذف یا تغییر رکوردها. */
    private fun migrateLegacyMeasurementValues(db: SQLiteDatabase) {
        val rows = mutableListOf<Pair<Long, String>>()
        db.rawQuery(
            "SELECT id, bust, waist, hip, shoulder, sleeve, arm, neck, dress_length FROM measurements",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val json = JSONObject()
                val legacy = mapOf(
                    GarmentMeasurementKey.BUST to cursor.getString(1),
                    GarmentMeasurementKey.WAIST to cursor.getString(2),
                    GarmentMeasurementKey.HIP to cursor.getString(3),
                    GarmentMeasurementKey.SHOULDER to cursor.getString(4),
                    GarmentMeasurementKey.SLEEVE_LENGTH to cursor.getString(5),
                    GarmentMeasurementKey.UPPER_ARM to cursor.getString(6),
                    GarmentMeasurementKey.NECK to cursor.getString(7),
                    GarmentMeasurementKey.DRESS_LENGTH to cursor.getString(8)
                )
                legacy.forEach { (key, raw) ->
                    parseMeasurementCentimeters(raw)?.takeIf { it > 0.0 }?.let {
                        json.put(key.name, it)
                    }
                }
                rows += cursor.getLong(0) to json.toString()
            }
        }
        rows.forEach { (id, json) ->
            db.update(
                "measurements",
                ContentValues().apply { put("measurement_values", json) },
                "id = ?",
                arrayOf(id.toString())
            )
        }
    }

    fun getCustomers(): List<TailorCustomer> {
        val result = mutableListOf<TailorCustomer>()
        readableDatabase.rawQuery(
            "SELECT id, first_name, last_name, phone, notes, created_at, photo_path FROM customers ORDER BY last_name, first_name",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result += TailorCustomer(
                cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4), cursor.getLong(5), cursor.getString(6)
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
            "SELECT id, first_name, last_name, phone, notes, created_at, photo_path FROM customers WHERE id = ?",
            arrayOf(id.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return TailorCustomer(
                cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4), cursor.getLong(5), cursor.getString(6)
            )
        }
    }

    fun updateCustomer(id: Long, firstName: String, lastName: String, phone: String, notes: String) {
        val values = ContentValues().apply {
            put("first_name", firstName.trim())
            put("last_name", lastName.trim())
            put("phone", phone.trim())
            put("notes", notes.trim())
        }
        writableDatabase.update("customers", values, "id = ?", arrayOf(id.toString()))
    }

    fun updateCustomerPhotoPath(id: Long, photoPath: String) {
        writableDatabase.update(
            "customers", ContentValues().apply { put("photo_path", photoPath) },
            "id = ?", arrayOf(id.toString())
        )
    }

    fun addMeasurement(
        customerId: Long, bust: String, waist: String, hip: String, shoulder: String,
        sleeve: String, arm: String, neck: String, dressLength: String, notes: String
    ): Long {
        val rawMeasurements = listOf(bust, waist, hip, shoulder, sleeve, arm, neck, dressLength)
            .map(String::trim)
            .filter(String::isNotEmpty)
        require(rawMeasurements.isNotEmpty()) { "حداقل یک اندازه باید ثبت شود." }
        require(rawMeasurements.all { parseMeasurementCentimeters(it) != null }) {
            "اندازه‌ها باید عدد معتبر بر حسب سانتی‌متر باشند."
        }
        val values = ContentValues().apply {
            put("customer_id", customerId)
            put("measured_at", System.currentTimeMillis())
            put("bust", bust.trim()); put("waist", waist.trim()); put("hip", hip.trim())
            put("shoulder", shoulder.trim()); put("sleeve", sleeve.trim()); put("arm", arm.trim())
            put("neck", neck.trim()); put("dress_length", dressLength.trim()); put("notes", notes.trim())
            put("measurement_values", legacyMeasurementJson(bust, waist, hip, shoulder, sleeve, arm, neck, dressLength))
        }
        return writableDatabase.insertOrThrow("measurements", null, values)
    }

    /**
     * ذخیره اندازه‌های توسعه‌یافته. ستون‌های قدیمی نیز برای اندازه‌های مشترک
     * پر می‌شوند تا صفحه‌های قبلی همچنان سازگار بمانند.
     */

    /** ذخیره اتمیک یک جلسه ساختاریافته و snapshot سازگار با نسخه‌های قبلی برنامه. */
    fun addMeasurementSession(
        session: MeasurementSession,
        observations: List<MeasurementObservation>,
        legacyValues: Map<GarmentMeasurementKey, Double> = observations.associate {
            it.measurementKey to it.valueCm
        },
        notes: String = "",
        requiredKeys: Set<GarmentMeasurementKey> = emptySet()
    ): String {
        val creationErrors = MeasurementSessionValidator.validateForCreation(session)
        require(creationErrors.isEmpty()) { creationErrors.joinToString(" ") }
        val validation = MeasurementSessionValidator.validate(session, observations, requiredKeys)
        require(validation.isValid) {
            validation.errors.joinToString(" ")
        }
        require(observations.isNotEmpty()) { "جلسه باید دست‌کم یک مشاهده اندازه بدن داشته باشد." }
        require(legacyValues.isNotEmpty()) { "حداقل یک اندازه برای snapshot سازگار لازم است." }
        val snapshotErrors = MeasurementSessionValidator.validateSnapshotValues(legacyValues) +
            MeasurementSessionValidator.validateSnapshotConsistency(legacyValues, observations)
        require(snapshotErrors.isEmpty()) { snapshotErrors.joinToString(" ") }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val legacyId = db.insertOrThrow(
                "measurements",
                null,
                measurementSnapshotValues(session.customerId, legacyValues, notes, session.capturedAt)
            )
            db.insertOrThrow(
                "measurement_sessions",
                null,
                ContentValues().apply {
                    put("session_id", session.sessionId)
                    put("customer_id", session.customerId)
                    put("legacy_measurement_id", legacyId)
                    put("captured_at", session.capturedAt)
                    put("schema_version", session.schemaVersion)
                    put("method", session.method.name)
                    put("conditions", session.conditions)
                    if (session.operatorId == null) putNull("operator_id") else put("operator_id", session.operatorId)
                    put("posture", session.posture.name)
                    put("status", session.status.name)
                }
            )
            observations.forEach { insertMeasurementObservation(db, it) }
            db.setTransactionSuccessful()
            return session.sessionId
        } finally {
            db.endTransaction()
        }
    }

    /** ویرایش جلسه و جایگزینی مشاهده‌ها در یک تراکنش؛ شناسه مشتری قابل تغییر نیست. */
    fun updateMeasurementSession(
        session: MeasurementSession,
        observations: List<MeasurementObservation>,
        legacyValues: Map<GarmentMeasurementKey, Double> = observations.associate {
            it.measurementKey to it.valueCm
        },
        notes: String = "",
        requiredKeys: Set<GarmentMeasurementKey> = emptySet()
    ): Boolean {
        val validation = MeasurementSessionValidator.validate(session, observations, requiredKeys)
        require(validation.isValid) { validation.errors.joinToString(" ") }
        require(observations.isNotEmpty()) { "جلسه باید دست‌کم یک مشاهده اندازه بدن داشته باشد." }
        require(legacyValues.isNotEmpty()) { "حداقل یک اندازه برای snapshot سازگار لازم است." }
        val snapshotErrors = MeasurementSessionValidator.validateSnapshotValues(legacyValues) +
            MeasurementSessionValidator.validateSnapshotConsistency(legacyValues, observations)
        require(snapshotErrors.isEmpty()) { snapshotErrors.joinToString(" ") }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val currentStatus = db.rawQuery(
                "SELECT status FROM measurement_sessions WHERE session_id = ? AND customer_id = ?",
                arrayOf(session.sessionId, session.customerId.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    readStoredMeasurementEnum<MeasurementSessionStatus>(cursor.getString(0), "status")
                } else null
            } ?: throw IllegalStateException("وضعیت فعلی جلسه قابل بازیابی نیست.")
            require(
                MeasurementSessionValidator.isAllowedStatusTransition(currentStatus, session.status)
            ) {
                "تغییر وضعیت جلسه مجاز نیست."
            }
            val changed = db.update(
                "measurement_sessions",
                ContentValues().apply {
                    put("captured_at", session.capturedAt)
                    put("schema_version", session.schemaVersion)
                    put("method", session.method.name)
                    put("conditions", session.conditions)
                    if (session.operatorId == null) putNull("operator_id") else put("operator_id", session.operatorId)
                    put("posture", session.posture.name)
                    put("status", session.status.name)
                },
                "session_id = ? AND customer_id = ?",
                arrayOf(session.sessionId, session.customerId.toString())
            )
            if (changed != 1) {
                db.setTransactionSuccessful()
                return false
            }
            val legacySnapshot = db.rawQuery(
                """SELECT m.id, m.measured_at FROM measurements m
                    INNER JOIN measurement_sessions s ON s.legacy_measurement_id = m.id
                    WHERE s.session_id = ? AND s.customer_id = ?""",
                arrayOf(session.sessionId, session.customerId.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) to cursor.getLong(1) else null
            }
            val legacyId = legacySnapshot?.first
            db.delete("measurement_observations", "session_id = ?", arrayOf(session.sessionId))
            observations.forEach { insertMeasurementObservation(db, it) }
            if (legacyId != null) {
                db.update(
                    "measurements",
                    measurementSnapshotValues(session.customerId, legacyValues, notes, legacySnapshot?.second),
                    "id = ? AND customer_id = ?",
                    arrayOf(legacyId.toString(), session.customerId.toString())
                )
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun getMeasurementSession(sessionId: String): StoredMeasurementSession? =
        readMeasurementSession(readableDatabase, sessionId)

    /** جلسات مشتری از جدید به قدیم؛ مشاهده‌ها همراه هر جلسه بازیابی می‌شوند. */
    fun getMeasurementSessions(customerId: Long): List<StoredMeasurementSession> {
        val ids = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT session_id FROM measurement_sessions WHERE customer_id = ? ORDER BY captured_at DESC, session_id DESC",
            arrayOf(customerId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getString(0)
        }
        return ids.mapNotNull { readMeasurementSession(readableDatabase, it) }
    }

    fun deleteMeasurementSession(sessionId: String, customerId: Long): Boolean =
        writableDatabase.delete(
            "measurement_sessions",
            "session_id = ? AND customer_id = ?",
            arrayOf(sessionId, customerId.toString())
        ) == 1

    private fun readMeasurementSession(
        db: SQLiteDatabase,
        sessionId: String
    ): StoredMeasurementSession? {
        val session = db.rawQuery(
            """SELECT session_id, customer_id, captured_at, schema_version, method,
                conditions, operator_id, posture, status
                FROM measurement_sessions WHERE session_id = ?""",
            arrayOf(sessionId)
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            MeasurementSession(
                sessionId = cursor.getString(0),
                customerId = cursor.getLong(1),
                capturedAt = cursor.getLong(2),
                schemaVersion = cursor.getInt(3),
                method = readStoredMeasurementEnum<MeasurementCaptureMethod>(cursor.getString(4), "method"),
                conditions = cursor.getString(5),
                operatorId = if (cursor.isNull(6)) null else cursor.getString(6),
                posture = readStoredMeasurementEnum<MeasurementPosture>(cursor.getString(7), "posture"),
                status = readStoredMeasurementEnum<MeasurementSessionStatus>(cursor.getString(8), "status")
            )
        }
        val observations = mutableListOf<MeasurementObservation>()
        db.rawQuery(
            """SELECT observation_id, session_id, measurement_key, value_cm, side,
                start_landmark_id, end_landmark_id, technique_id, origin, correction_note
                FROM measurement_observations WHERE session_id = ? ORDER BY measurement_key""",
            arrayOf(sessionId)
        ).use { cursor ->
            while (cursor.moveToNext()) observations += MeasurementObservation(
                observationId = cursor.getString(0),
                sessionId = cursor.getString(1),
                measurementKey = readStoredMeasurementEnum<GarmentMeasurementKey>(cursor.getString(2), "measurement_key"),
                valueCm = cursor.getDouble(3),
                side = if (cursor.isNull(4)) null else readStoredMeasurementEnum<MeasurementSide>(cursor.getString(4), "side"),
                startLandmarkId = if (cursor.isNull(5)) null else cursor.getString(5),
                endLandmarkId = if (cursor.isNull(6)) null else cursor.getString(6),
                techniqueId = if (cursor.isNull(7)) null else cursor.getString(7),
                origin = readStoredMeasurementEnum<MeasurementObservationOrigin>(cursor.getString(8), "origin"),
                correctionNote = if (cursor.isNull(9)) null else cursor.getString(9)
            )
        }
        return StoredMeasurementSession(session, observations)
    }

    private fun insertMeasurementObservation(db: SQLiteDatabase, observation: MeasurementObservation) {
        db.insertOrThrow(
            "measurement_observations",
            null,
            ContentValues().apply {
                put("observation_id", observation.observationId)
                put("session_id", observation.sessionId)
                put("measurement_key", observation.measurementKey.name)
                put("value_cm", observation.valueCm)
                if (observation.side == null) putNull("side") else put("side", observation.side.name)
                if (observation.startLandmarkId == null) putNull("start_landmark_id") else put("start_landmark_id", observation.startLandmarkId)
                if (observation.endLandmarkId == null) putNull("end_landmark_id") else put("end_landmark_id", observation.endLandmarkId)
                if (observation.techniqueId == null) putNull("technique_id") else put("technique_id", observation.techniqueId)
                put("origin", observation.origin.name)
                if (observation.correctionNote == null) putNull("correction_note") else put("correction_note", observation.correctionNote)
            }
        )
    }

    private fun measurementSnapshotValues(
        customerId: Long,
        values: Map<GarmentMeasurementKey, Double>,
        notes: String,
        measuredAt: Long?
    ): ContentValues {
        val json = JSONObject().apply {
            values.forEach { (key, value) -> put(key.name, value) }
        }
        return ContentValues().apply {
            put("customer_id", customerId)
            if (measuredAt == null) put("measured_at", System.currentTimeMillis()) else put("measured_at", measuredAt)
            put("measurement_values", json.toString())
            put("bust", values[GarmentMeasurementKey.BUST]?.toString() ?: "")
            put("waist", values[GarmentMeasurementKey.WAIST]?.toString() ?: "")
            put("hip", values[GarmentMeasurementKey.HIP]?.toString() ?: "")
            put("shoulder", values[GarmentMeasurementKey.SHOULDER]?.toString() ?: "")
            put("sleeve", values[GarmentMeasurementKey.SLEEVE_LENGTH]?.toString() ?: "")
            put("arm", values[GarmentMeasurementKey.UPPER_ARM]?.toString() ?: "")
            put("neck", values[GarmentMeasurementKey.NECK]?.toString() ?: "")
            put("dress_length", values[GarmentMeasurementKey.DRESS_LENGTH]?.toString() ?: "")
            put("notes", notes.trim())
        }
    }

    fun addDetailedMeasurement(
        customerId: Long,
        values: Map<GarmentMeasurementKey, Double>,
        notes: String = ""
    ): Long {
        require(values.isNotEmpty()) { "حداقل یک اندازه باید برای ذخیره ثبت شود." }
        require(values.values.all { it.isFinite() && it > 0.0 && it <= 500.0 }) {
            "تمام اندازه‌ها باید عدد معتبر بر حسب سانتی‌متر باشند."
        }
        val json = JSONObject().apply {
            values.forEach { (key, value) -> put(key.name, value) }
        }
        val content = ContentValues().apply {
            put("customer_id", customerId)
            put("measured_at", System.currentTimeMillis())
            put("measurement_values", json.toString())
            put("bust", values[GarmentMeasurementKey.BUST]?.toString() ?: "")
            put("waist", values[GarmentMeasurementKey.WAIST]?.toString() ?: "")
            put("hip", values[GarmentMeasurementKey.HIP]?.toString() ?: "")
            put("shoulder", values[GarmentMeasurementKey.SHOULDER]?.toString() ?: "")
            put("sleeve", values[GarmentMeasurementKey.SLEEVE_LENGTH]?.toString() ?: "")
            put("arm", values[GarmentMeasurementKey.UPPER_ARM]?.toString() ?: "")
            put("neck", values[GarmentMeasurementKey.NECK]?.toString() ?: "")
            put("dress_length", values[GarmentMeasurementKey.DRESS_LENGTH]?.toString() ?: "")
            put("notes", notes.trim())
        }
        return writableDatabase.insertOrThrow("measurements", null, content)
    }

    /**
     * اصلاح یک سابقهٔ موجود بدون ساخت رکورد تازه و بدون تغییر زمان اندازه‌گیری اولیه.
     * شناسه مشتری نیز در شرط به‌روزرسانی می‌آید تا سابقهٔ مشتری دیگر قابل دست‌کاری نباشد.
     */
    fun updateDetailedMeasurement(
        customerId: Long,
        measurementId: Long,
        values: Map<GarmentMeasurementKey, Double>,
        notes: String = ""
    ): Boolean {
        require(values.isNotEmpty()) { "حداقل یک اندازه باید برای ذخیره ثبت شود." }
        require(values.values.all { it.isFinite() && it > 0.0 && it <= 500.0 }) {
            "تمام اندازه‌ها باید عدد معتبر بر حسب سانتی‌متر باشند."
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val measuredAt = db.rawQuery(
                "SELECT measured_at FROM measurements WHERE id = ? AND customer_id = ?",
                arrayOf(measurementId.toString(), customerId.toString())
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
            if (measuredAt == null) {
                db.setTransactionSuccessful()
                return false
            }
            val changed = db.update(
                "measurements",
                measurementSnapshotValues(customerId, values, notes, measuredAt),
                "id = ? AND customer_id = ?",
                arrayOf(measurementId.toString(), customerId.toString())
            )
            if (changed != 1) {
                db.setTransactionSuccessful()
                return false
            }

            // اگر این snapshot به جلسه ساختاریافته متصل باشد، مشاهده‌ها نیز هم‌زمان به‌روز می‌شوند.
            val sessionId = db.rawQuery(
                "SELECT session_id FROM measurement_sessions WHERE legacy_measurement_id = ?",
                arrayOf(measurementId.toString())
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            if (sessionId != null) {
                val stored = readMeasurementSession(db, sessionId)
                    ?: throw IllegalStateException("جلسه متصل به سابقه اندازه‌گیری پیدا نشد.")
                val oldByKey = stored.observations.associateBy { it.measurementKey }
                val observations = values.mapNotNull { (key, value) ->
                    if (MeasurementCatalog.definition(key).kind != MeasurementValueKind.BODY) return@mapNotNull null
                    val previous = oldByKey[key]
                    previous?.copy(valueCm = value) ?: run {
                        val protocol = MeasurementProtocolCatalog.definition(key)
                        MeasurementObservation(
                            observationId = java.util.UUID.randomUUID().toString(),
                            sessionId = sessionId,
                            measurementKey = key,
                            valueCm = value,
                            side = when {
                                key.name.endsWith("_LEFT") -> MeasurementSide.LEFT
                                key.name.endsWith("_RIGHT") -> MeasurementSide.RIGHT
                                else -> null
                            },
                            startLandmarkId = protocol.startLandmarkId,
                            endLandmarkId = protocol.endLandmarkId,
                            techniqueId = protocol.techniqueId
                        )
                    }
                }
                val snapshotErrors = MeasurementSessionValidator.validateSnapshotValues(values) +
                    MeasurementSessionValidator.validateSnapshotConsistency(values, observations)
                require(snapshotErrors.isEmpty()) { snapshotErrors.joinToString(" ") }
                val validation = MeasurementSessionValidator.validate(stored.session, observations)
                require(validation.isValid) { validation.errors.joinToString(" ") }
                db.update(
                    "measurement_sessions",
                    ContentValues().apply { put("conditions", notes.trim()) },
                    "session_id = ?",
                    arrayOf(sessionId)
                )
                db.delete("measurement_observations", "session_id = ?", arrayOf(sessionId))
                observations.forEach { insertMeasurementObservation(db, it) }
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    private fun legacyMeasurementJson(
        bust: String, waist: String, hip: String, shoulder: String,
        sleeve: String, arm: String, neck: String, dressLength: String
    ): String = JSONObject().apply {
        val legacy = mapOf(
            GarmentMeasurementKey.BUST to bust,
            GarmentMeasurementKey.WAIST to waist,
            GarmentMeasurementKey.HIP to hip,
            GarmentMeasurementKey.SHOULDER to shoulder,
            GarmentMeasurementKey.SLEEVE_LENGTH to sleeve,
            GarmentMeasurementKey.UPPER_ARM to arm,
            GarmentMeasurementKey.NECK to neck,
            GarmentMeasurementKey.DRESS_LENGTH to dressLength
        )
        legacy.forEach { (key, raw) ->
            parseMeasurementCentimeters(raw)?.takeIf { it > 0.0 }?.let { put(key.name, it) }
        }
    }.toString()

    fun getMeasurements(customerId: Long): List<TailorMeasurement> {
        val result = mutableListOf<TailorMeasurement>()
        readableDatabase.rawQuery(
            """SELECT id, customer_id, measured_at, bust, waist, hip, shoulder,
                sleeve, arm, neck, dress_length, notes, measurement_values
                FROM measurements WHERE customer_id = ? ORDER BY measured_at DESC, id DESC""",
            arrayOf(customerId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += TailorMeasurement(
                cursor.getLong(0), cursor.getLong(1), cursor.getLong(2),
                cursor.getString(3), cursor.getString(4), cursor.getString(5),
                cursor.getString(6), cursor.getString(7), cursor.getString(8),
                cursor.getString(9), cursor.getString(10), cursor.getString(11), cursor.getString(12)
            )
        }
        return result
    }

    fun addOrder(
        customerId: Long?, customerName: String, garmentType: String, description: String,
        dueDate: String, totalAmount: Long, deposit: Long, notes: String
    ): Long {
        require(customerName.isNotBlank()) { "نام مشتری برای ثبت سفارش الزامی است." }
        require(garmentType.isNotBlank()) { "نوع لباس برای ثبت سفارش الزامی است." }
        require(totalAmount > 0L) { "مبلغ کل سفارش باید بیشتر از صفر باشد." }
        require(deposit in 0L..totalAmount) { "بیعانه باید بین صفر و مبلغ کل سفارش باشد." }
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
        val db = writableDatabase
        db.beginTransaction()
        try {
            val orderId = db.insertOrThrow("orders", null, values)
            if (deposit > 0L) {
                val payment = ContentValues().apply {
                    put("order_id", orderId)
                    if (customerId == null) putNull("customer_id") else put("customer_id", customerId)
                    put("customer_name", customerName.trim())
                    put("amount", deposit)
                    put("paid_at", System.currentTimeMillis())
                    put("method", "بیعانه اولیه")
                    put("notes", "بیعانه هنگام ثبت سفارش")
                }
                db.insertOrThrow("payments", null, payment)
            }
            db.setTransactionSuccessful()
            return orderId
        } finally {
            db.endTransaction()
        }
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

    fun addPayment(orderId: Long?, customerId: Long?, customerName: String, amount: Long, method: String, notes: String): Long {
        require(amount > 0L) { "مبلغ دریافتی باید بیشتر از صفر باشد." }
        require(method.isNotBlank()) { "روش دریافت باید مشخص باشد." }
        val values = ContentValues().apply {
            if (orderId == null) putNull("order_id") else put("order_id", orderId)
            if (customerId == null) putNull("customer_id") else put("customer_id", customerId)
            put("customer_name", customerName.trim())
            put("amount", amount)
            put("paid_at", System.currentTimeMillis())
            put("method", method.trim())
            put("notes", notes.trim())
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (orderId != null) {
                val order = db.rawQuery(
                    "SELECT total_amount FROM orders WHERE id = ?",
                    arrayOf(orderId.toString())
                ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
                    ?: throw IllegalArgumentException("سفارش انتخاب‌شده وجود ندارد.")
                val alreadyPaid = db.rawQuery(
                    "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE order_id = ?",
                    arrayOf(orderId.toString())
                ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
                require(amount <= (order - alreadyPaid).coerceAtLeast(0L)) {
                    "مبلغ دریافتی از مانده سفارش بیشتر است."
                }
            }
            val id = db.insertOrThrow("payments", null, values)
            if (orderId != null) {
                val sum = db.rawQuery(
                    "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE order_id = ?",
                    arrayOf(orderId.toString())
                ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
                db.update(
                    "orders", ContentValues().apply { put("deposit", sum) },
                    "id = ?", arrayOf(orderId.toString())
                )
            }
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun getPayments(): List<TailorPayment> {
        val result = mutableListOf<TailorPayment>()
        readableDatabase.rawQuery(
            "SELECT id, order_id, customer_id, customer_name, amount, paid_at, method, notes FROM payments ORDER BY paid_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) result += TailorPayment(
                c.getLong(0), if (c.isNull(1)) null else c.getLong(1),
                if (c.isNull(2)) null else c.getLong(2), c.getString(3),
                c.getLong(4), c.getLong(5), c.getString(6), c.getString(7)
            )
        }
        return result
    }

    fun addExpense(category: String, amount: Long, expenseDate: String, notes: String): Long {
        val values = ContentValues().apply {
            put("category", category.trim())
            put("amount", amount)
            put("expense_date", expenseDate.trim())
            put("notes", notes.trim())
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("expenses", null, values)
    }

    fun getExpenses(): List<TailorExpense> {
        val result = mutableListOf<TailorExpense>()
        readableDatabase.rawQuery(
            "SELECT id, category, amount, expense_date, notes, created_at FROM expenses ORDER BY created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) result += TailorExpense(c.getLong(0), c.getString(1), c.getLong(2), c.getString(3), c.getString(4), c.getLong(5))
        }
        return result
    }

    /** ثبت پیش‌نویس پس از اعتبارسنجی خروجی موتور و واحد سانتی‌متر. */
    fun savePatternDraft(customerId: Long, garmentId: String, garmentCategory: String, garmentName: String, sourceJson: String): String {
        require(garmentId.isNotBlank() && garmentName.isNotBlank()) { "مدل لباس باید مشخص باشد." }
        require(garmentCategory in setOf("WOMEN", "MEN", "CHILDREN")) { "گروه لباس معتبر نیست." }
        val id = "pattern-" + java.util.UUID.randomUUID().toString()
        PatternDocumentJsonCodec.validateForRecord(sourceJson, id, garmentId, 1)
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("id", id); put("customer_id", customerId); put("garment_id", garmentId)
            put("garment_category", garmentCategory); put("garment_name", garmentName.trim())
            put("source_json", sourceJson); put("revision", 1); put("status", PatternDocumentStatus.DRAFT.name)
            put("created_at", now); put("updated_at", now)
        }
        writableDatabase.insertOrThrow("pattern_documents", null, values)
        return id
    }

    /** فقط پیش‌نویس قابل ویرایش است؛ نسخه نهایی تغییرناپذیر می‌ماند. */
    fun updatePatternDraft(id: String, sourceJson: String): Int {
        val db = writableDatabase
        val current = getPatternRecord(db, id) ?: throw IllegalArgumentException("پیش‌نویس الگو پیدا نشد.")
        require(current.status == PatternDocumentStatus.DRAFT) { "الگوی نهایی‌شده قابل ویرایش نیست." }
        val nextRevision = current.revision + 1
        PatternDocumentJsonCodec.validateForRecord(sourceJson, id, current.garmentId, nextRevision)
        val changed = db.update("pattern_documents", ContentValues().apply {
            put("source_json", sourceJson); put("revision", nextRevision); put("updated_at", System.currentTimeMillis())
        }, "id = ? AND status = 'DRAFT'", arrayOf(id))
        check(changed == 1) { "ذخیره پیش‌نویس انجام نشد." }
        return nextRevision
    }

    /** با تأیید صریح کاربر، پیش‌نویس اعتبارسنجی و به نسخه نهایی قفل می‌شود. */
    fun finalizePatternDraft(id: String): TailorPatternRecord {
        val db = writableDatabase
        val current = getPatternRecord(db, id) ?: throw IllegalArgumentException("پیش‌نویس الگو پیدا نشد.")
        require(current.status == PatternDocumentStatus.DRAFT) { "این الگو قبلاً نهایی شده است." }
        PatternDocumentJsonCodec.validateForFinalization(current.sourceJson, id, current.garmentId, current.revision)
        val now = System.currentTimeMillis()
        val changed = db.update("pattern_documents", ContentValues().apply {
            put("status", PatternDocumentStatus.FINAL.name); put("updated_at", now); put("finalized_at", now)
        }, "id = ? AND status = 'DRAFT'", arrayOf(id))
        check(changed == 1) { "نهایی‌سازی الگو انجام نشد." }
        return getPatternRecord(db, id) ?: error("نسخه نهایی ذخیره‌شده قابل بازیابی نیست.")
    }

    fun getPatternDocument(id: String): TailorPatternRecord? = getPatternRecord(readableDatabase, id)

    fun getPatternDocuments(customerId: Long): List<TailorPatternRecord> {
        val result = mutableListOf<TailorPatternRecord>()
        readableDatabase.rawQuery("SELECT id, customer_id, garment_id, garment_category, garment_name, source_json, revision, status, created_at, updated_at, finalized_at FROM pattern_documents WHERE customer_id = ? ORDER BY updated_at DESC", arrayOf(customerId.toString())).use { cursor ->
            while (cursor.moveToNext()) result += cursor.toPatternRecord()
        }
        return result
    }

    private fun getPatternRecord(db: SQLiteDatabase, id: String): TailorPatternRecord? =
        db.rawQuery("SELECT id, customer_id, garment_id, garment_category, garment_name, source_json, revision, status, created_at, updated_at, finalized_at FROM pattern_documents WHERE id = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToFirst()) cursor.toPatternRecord() else null
        }

    private fun android.database.Cursor.toPatternRecord() = TailorPatternRecord(
        getString(0), getLong(1), getString(2), getString(3), getString(4), getString(5), getInt(6),
        PatternDocumentStatus.valueOf(getString(7)), getLong(8), getLong(9), if (isNull(10)) null else getLong(10)
    )

    fun updateOrderStatus(orderId: Long, status: String) {
        writableDatabase.update(
            "orders", ContentValues().apply { put("status", status) },
            "id = ?", arrayOf(orderId.toString())
        )
    }
}
