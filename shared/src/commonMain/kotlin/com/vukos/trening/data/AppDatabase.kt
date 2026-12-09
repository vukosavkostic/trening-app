package com.vukos.trening.data

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import androidx.room.useWriterConnection
import androidx.room.immediateTransaction
import kotlinx.coroutines.IO

@Database(
    entities = [
        Exercise::class, Routine::class, RoutineExercise::class, Workout::class, WorkoutSet::class,
        BodyEntry::class, BodyPhoto::class, FoodEntry::class,
    ],
    version = 3,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exercises(): ExerciseDao
    abstract fun routines(): RoutineDao
    abstract fun workouts(): WorkoutDao
    abstract fun body(): BodyDao
    abstract fun food(): FoodDao
    abstract fun sync(): SyncDao

    companion object {
        const val NAME = "trening.db"

        /** v3: nacin logovanja setova uz vezbu. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE exercise ADD COLUMN trackType TEXT NOT NULL DEFAULT 'weight'")
            }
        }

        /** v2: tip seta, beleska uz vezbu, obimi tela i % masti. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE workout_set ADD COLUMN setType TEXT NOT NULL DEFAULT 'normal'")
                connection.execSQL("ALTER TABLE exercise ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                for (c in listOf("waistCm", "chestCm", "armCm", "thighCm", "bodyFatPct"))
                    connection.execSQL("ALTER TABLE body_entry ADD COLUMN $c REAL")
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
    }
}

// Room generise implementaciju za svaku platformu.
@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Transakcija nad bazom: DAO pozivi unutar bloka idu kroz istu konekciju. */
suspend fun <R> AppDatabase.transaction(block: suspend () -> R): R =
    useWriterConnection { it.immediateTransaction { block() } }

/** Pravi bazu: [builder] daje platforma (putanja fajla), ovde se dodaju migracije i drajver. */
fun buildDatabase(builder: RoomDatabase.Builder<AppDatabase>, driver: androidx.sqlite.SQLiteDriver): AppDatabase =
    builder.addMigrations(*AppDatabase.MIGRATIONS)
        .setDriver(driver)
        .setQueryCoroutineContext(kotlinx.coroutines.Dispatchers.IO)
        .build()
