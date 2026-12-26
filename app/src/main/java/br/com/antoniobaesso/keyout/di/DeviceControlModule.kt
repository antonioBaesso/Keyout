package br.com.antoniobaesso.keyout.di

import br.com.antoniobaesso.keyout.feature.devicecontrol.data.DevicePolicyController
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.DeviceController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface DeviceControlModule {
    @Binds
    fun deviceController(implementation: DevicePolicyController): DeviceController
}
