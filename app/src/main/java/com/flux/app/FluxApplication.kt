package com.flux.app

import android.app.Application
import com.flux.app.data.AppContainer

class FluxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.flux.app.gifts.Nft.init(this)
        container = AppContainer(this)
    }

    companion object {
        lateinit var container: AppContainer
            private set
    }
}
