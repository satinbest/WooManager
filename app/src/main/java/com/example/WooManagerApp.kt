package com.example

import android.app.Application
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.core.common.NetworkMonitor
import com.example.core.security.AppPreferences
import com.example.core.security.StoreCredentialStore
import com.example.data.local.WooDatabase
import com.example.data.repository.WooRepository
import com.example.feature.notifications.StoreNotificationHelper

class AppContainer(application: Application) {
    val preferences = AppPreferences(application)
    val credentialStore = StoreCredentialStore(application)
    val networkMonitor = NetworkMonitor(application)
    val healthStore = com.example.core.network.StoreHealthStore(application)
    val database: WooDatabase = Room.databaseBuilder(
        application,
        WooDatabase::class.java,
        "woomanager_cache.db",
    )
        .addMigrations(WooDatabase.MIGRATION_1_2)
        .build()

    val notificationRepository = com.example.feature.notifications.NotificationRepository(
        appContext = application,
        notificationDao = database.notificationDao(),
        cacheDao = database.cacheDao(),
    )

    val repository = WooRepository(
        cacheDao = database.cacheDao(),
        credentialStore = credentialStore,
        networkMonitor = networkMonitor,
        healthStore = healthStore,
    )
}

class WooManagerApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        StoreNotificationHelper.createChannel(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this).maxSizePercent(0.20).build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("coil_images"))
                .maxSizePercent(0.05)
                .build()
        }
        .crossfade(true)
        .build()
}
