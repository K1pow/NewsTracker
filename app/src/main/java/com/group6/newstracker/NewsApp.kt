package com.group6.newstracker

import android.app.Application
import com.group6.newstracker.di.AppContainer

open class NewsApp : Application() {
    val container: AppContainer by lazy { createContainer() }

    /** Тесты переопределяют этот метод, чтобы не обращаться к настоящему серверу. */
    protected open fun createContainer() = AppContainer(this)
}
