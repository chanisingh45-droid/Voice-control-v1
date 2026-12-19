package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "command_logs")
data class CommandLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transcript: String,
    val actionName: String,
    val badge: String,
    val spokenResponse: String,
    val detailMessage: String,
    val success: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerPhrase: String,
    val description: String,
    val stepsJson: String,
    val iconKey: String = "bolt",
    val enabled: Boolean = true,
    val lastRunMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_notes")
data class VoiceNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val createdAtMs: Long = System.currentTimeMillis()
)
