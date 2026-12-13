package com.cafeboober.naver

import android.app.Application
import com.cafeboober.naver.app.AppContainer

class CafeApp : Application() {
    val container by lazy { AppContainer(this) }
}
