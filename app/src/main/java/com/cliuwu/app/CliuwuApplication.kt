package com.cliuwu.app

import android.app.Application

class CliuwuApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
