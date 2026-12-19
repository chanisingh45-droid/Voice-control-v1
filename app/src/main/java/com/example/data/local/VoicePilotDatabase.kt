package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        CommandLogEntity::class,
        RoutineEntity::class,
        VoiceNoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VoicePilotDatabase : RoomDatabase() {
    abstract fun commandLogDao(): CommandLogDao
    abstract fun routineDao(): RoutineDao
    abstract fun voiceNoteDao(): VoiceNoteDao

    companion object {
        @Volatile
        private var INSTANCE: VoicePilotDatabase? = null

        private val dbScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun getInstance(context: Context): VoicePilotDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoicePilotDatabase::class.java,
                    "voice_pilot.db"
                )
                    .addCallback(SeedCallback(context.applicationContext))
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        private class SeedCallback(private val context: Context) : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                dbScope.launch {
                    getInstance(context).routineDao().insertAll(defaultStarterRoutines())
                }
            }
        }

        fun defaultStarterRoutines(): List<RoutineEntity> = listOf(
            RoutineEntity(
                name = "Morning Briefing",
                triggerPhrase = "good morning",
                description = "Checks battery, date & time, and sets media volume to 50%",
                iconKey = "sunny",
                stepsJson = """[
                    {"action":"CHECK_TIME_DATE","summary":"Read time & date"},
                    {"action":"CHECK_BATTERY","summary":"Report battery level"},
                    {"action":"ADJUST_VOLUME","summary":"Set media volume 50%","value":"50","target":"media"}
                ]"""
            ),
            RoutineEntity(
                name = "Night Mode",
                triggerPhrase = "bedtime mode",
                description = "Turns flashlight off, lowers media volume, and sets 7:00 AM alarm",
                iconKey = "night",
                stepsJson = """[
                    {"action":"FLASHLIGHT_OFF","summary":"Flashlight OFF"},
                    {"action":"ADJUST_VOLUME","summary":"Lower media volume 10%","value":"10","target":"media"},
                    {"action":"SET_ALARM","summary":"Set alarm for 7:00 AM","value":"7:00","target":"Wake up"}
                ]"""
            ),
            RoutineEntity(
                name = "Focus Session",
                triggerPhrase = "focus mode",
                description = "Mutes media volume and starts a 25-minute Pomodoro timer",
                iconKey = "timer",
                stepsJson = """[
                    {"action":"ADJUST_VOLUME","summary":"Mute media volume","value":"0","target":"media"},
                    {"action":"SET_TIMER","summary":"25-minute focus timer","value":"1500","target":"Focus session"}
                ]"""
            ),
            RoutineEntity(
                name = "Device Diagnostics",
                triggerPhrase = "status report",
                description = "Reads battery health, volume, ringer mode, and network status",
                iconKey = "shield",
                stepsJson = """[
                    {"action":"DEVICE_STATUS","summary":"Full device status check"}
                ]"""
            )
        )
    }
}
