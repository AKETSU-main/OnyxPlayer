package com.onyxplayer

import android.app.Application
import com.onyxplayer.data.LibraryStore
import com.onyxplayer.data.TdLibEngine
import com.onyxplayer.data.UiStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class OnyxPlayerApplication : Application() {
    lateinit var telegram: TdLibEngine
        private set

    lateinit var library: LibraryStore
        private set

    private val _uiStyle = MutableStateFlow(UiStyle.Standard)
    val uiStyle: StateFlow<UiStyle> = _uiStyle.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        telegram = TdLibEngine(this)
        library = LibraryStore(this)
        _uiStyle.value = library.uiStyle()
        telegram.start()
    }

    fun setUiStyle(style: UiStyle) {
        library.setUiStyle(style)
        _uiStyle.value = style
    }
}
