package br.com.antoniobaesso.keyout.di

import android.content.Context
import androidx.room.Room
import br.com.antoniobaesso.keyout.feature.history.data.RoomUsageHistory
import br.com.antoniobaesso.keyout.feature.history.domain.UsageHistory
import br.com.antoniobaesso.keyout.feature.limits.data.AppNames
import br.com.antoniobaesso.keyout.feature.limits.data.LauncherAppNames
import br.com.antoniobaesso.keyout.feature.limits.data.LimitsDao
import br.com.antoniobaesso.keyout.feature.limits.data.LimitsDatabase
import br.com.antoniobaesso.keyout.feature.limits.data.RoomLimitsStore
import br.com.antoniobaesso.keyout.feature.limits.data.SystemDayClock
import br.com.antoniobaesso.keyout.feature.limits.data.SystemUsageSource
import br.com.antoniobaesso.keyout.feature.limits.domain.DayClock
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitsStore
import br.com.antoniobaesso.keyout.feature.limits.domain.UsageSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LimitsModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): LimitsDatabase =
        Room.databaseBuilder(context, LimitsDatabase::class.java, LimitsDatabase.NAME)
            .addMigrations(LimitsDatabase.PER_DAY)
            .build()

    @Provides
    fun dao(database: LimitsDatabase): LimitsDao = database.dao()

    @Provides
    fun store(implementation: RoomLimitsStore): LimitsStore = implementation

    @Provides
    fun names(implementation: LauncherAppNames): AppNames = implementation

    @Provides
    fun history(implementation: RoomUsageHistory): UsageHistory = implementation

    @Provides
    fun usage(implementation: SystemUsageSource): UsageSource = implementation

    @Provides
    fun clock(implementation: SystemDayClock): DayClock = implementation
}
