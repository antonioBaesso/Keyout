package br.com.antoniobaesso.keyout.di

import android.content.Context
import br.com.antoniobaesso.keyout.feature.guardian.data.AndroidBootClock
import br.com.antoniobaesso.keyout.feature.guardian.data.PreferencesGuardianStore
import br.com.antoniobaesso.keyout.feature.guardian.domain.BootClock
import br.com.antoniobaesso.keyout.feature.guardian.domain.GuardianStore
import br.com.antoniobaesso.keyout.feature.guardian.domain.SecretHasher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GuardianModule {
    @Provides
    @Singleton
    fun store(@ApplicationContext context: Context): GuardianStore =
        PreferencesGuardianStore(context, PreferencesGuardianStore.NAME)

    @Provides
    fun clock(implementation: AndroidBootClock): BootClock = implementation

    @Provides
    fun hasher(): SecretHasher = SecretHasher(SecretHasher.DEFAULT_ITERATIONS, Dispatchers.Default)
}
