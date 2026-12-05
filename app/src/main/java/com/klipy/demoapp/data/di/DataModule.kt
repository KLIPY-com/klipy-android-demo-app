package com.klipy.demoapp.data.di

import com.klipy.demoapp.data.KlipyRepositoryImpl
import com.klipy.demoapp.data.infrastructure.DeviceInfoProvider
import com.klipy.demoapp.data.infrastructure.DeviceInfoProviderImpl
import com.klipy.demoapp.data.infrastructure.ScreenMeasurementsProvider
import com.klipy.demoapp.data.infrastructure.ScreenMeasurementsProviderImpl
import com.klipy.demoapp.domain.KlipyRepository
import com.klipy.sdk.KlipyClientConfig
import com.klipy.sdk.KlipySdk
import org.koin.android.ext.koin.androidApplication
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.math.roundToInt
import com.klipy.sdk.KlipyRepository as SdkRepository

val dataModule = module {
    single<DeviceInfoProvider> { DeviceInfoProviderImpl(androidApplication().applicationContext) }
    single<ScreenMeasurementsProvider> {
        ScreenMeasurementsProviderImpl(androidApplication().applicationContext)
    }
    single<SdkRepository> {
        KlipySdk.create(
            context = androidApplication().applicationContext,
            apiKey = get(named("secretKey")),
            config = KlipyClientConfig(
                customerId = get<DeviceInfoProvider>().getCustomerId(),
                collectAdvertisingId = false
            )
        )
    }
    factory<KlipyRepository> {
        val client = get<SdkRepository>()
        val measurements = get<ScreenMeasurementsProvider>()
        val context = androidApplication().applicationContext
        KlipyRepositoryImpl(client) {
            val density = measurements.getDensityScaleFactor()
            KlipySdk.updateScreenMeasurements(
                client, context,
                (measurements.mediaSelectorContainer.width * density).roundToInt(),
                (measurements.mediaSelectorContainer.height * density).roundToInt()
            )
        }
    }
}
