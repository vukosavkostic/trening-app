package com.vukos.trening.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Exercise::class, Routine::class, RoutineExercise::class, Workout::class, WorkoutSet::class,
        BodyEntry::class, BodyPhoto::class, FoodEntry::class,
    ],
    version = 6,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exercises(): ExerciseDao
    abstract fun routines(): RoutineDao
    abstract fun workouts(): WorkoutDao
    abstract fun body(): BodyDao
    abstract fun food(): FoodDao
    abstract fun sync(): SyncDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build()

        const val NAME = "trening.db"

        /** v6: ponavljanja u rezervi posle seta (RIR). Postojeci setovi ostaju bez vrednosti. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = mutableSetOf<String>()
                db.query("PRAGMA table_info(workout_set)").use { c -> while (c.moveToNext()) cols += c.getString(c.getColumnIndexOrThrow("name")) }
                if ("rir" !in cols) db.execSQL("ALTER TABLE workout_set ADD COLUMN rir INTEGER")
            }
        }

        /**
         * v5: vreme stikliranja seta. Verzija 0.24 sa druge grane je u v4 vec dodala doneAt,
         * pa se kolona dodaje samo ako je nema (obe v4 baze stizu do iste v5).
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = mutableSetOf<String>()
                db.query("PRAGMA table_info(workout_set)").use { c -> while (c.moveToNext()) cols += c.getString(c.getColumnIndexOrThrow("name")) }
                if ("restSec" !in cols) db.execSQL("ALTER TABLE workout_set ADD COLUMN restSec INTEGER")
                if ("doneAt" !in cols) db.execSQL("ALTER TABLE workout_set ADD COLUMN doneAt INTEGER")
            }
        }

        /** v4: stvarna pauza posle seta. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_set ADD COLUMN restSec INTEGER")
            }
        }

        /** v3: nacin logovanja setova uz vezbu. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise ADD COLUMN trackType TEXT NOT NULL DEFAULT 'weight'")
            }
        }

        /** v2: tip seta, beleska uz vezbu, obimi tela i % masti. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_set ADD COLUMN setType TEXT NOT NULL DEFAULT 'normal'")
                db.execSQL("ALTER TABLE exercise ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                for (c in listOf("waistCm", "chestCm", "armCm", "thighCm", "bodyFatPct"))
                    db.execSQL("ALTER TABLE body_entry ADD COLUMN $c REAL")
            }
        }
    }
}
