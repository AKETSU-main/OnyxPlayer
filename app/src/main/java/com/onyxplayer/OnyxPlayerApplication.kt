package com.onyxplayer

import android.app.Application
import com.onyxplayer.data.LibraryStore
import com.onyxplayer.data.TdLibEngine

class OnyxPlayerApplication : Application() {
    lateinit var telegram: TdLibEngine
        private set

    lateinit var library: LibraryStore
        private set

    override fun onCreate() {
        super.onCreate()
        telegram = TdLibEngine(this)
        library = LibraryStore(this)
        telegram.start()
    }
}
