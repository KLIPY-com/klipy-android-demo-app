package com.klipy.demoapp.data.di

import com.klipy.demoapp.BuildConfig
import org.koin.core.qualifier.named
import org.koin.dsl.module

val networkModule = module {
    // A local build can supply KLIPY_API_KEY; otherwise use the existing cached demo feed.
    single(named("secretKey")) {
        BuildConfig.KLIPY_API_KEY.ifEmpty {
            "Y9qk261ZOzIZMj6Y8OYOMsDcK6we3rHfYOvgZX8rfAIHorqidaM5RjTD0gQfvdnY"
        }
    }
}
