package com.example.dailystrength.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workouts")
data class Workout(
    @PrimaryKey val date: String,
    val pushups: Int,
    val squats: Int,
    val abs: Int,
    val plankSeconds: Int,
    val note: String = ""
)
