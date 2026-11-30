package com.lectoscan.di

import android.content.Context
import androidx.room.Room
import com.lectoscan.data.AppDatabase
import com.lectoscan.data.SessionRepository
import com.lectoscan.scan.OcrEngine
import com.lectoscan.update.Updater

class AppContainer(context: Context) {
    val database: AppDatabase = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "lectoscan.db"
    ).addMigrations(AppDatabase.MIGRATION_1_2).build()

    val repository: SessionRepository = SessionRepository(database, context.applicationContext.filesDir)

    val ocrEngine: OcrEngine by lazy { OcrEngine() }

    val updater: Updater by lazy { Updater(context.applicationContext) }
}
