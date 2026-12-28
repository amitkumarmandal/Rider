package com.rider.app

import android.app.Application
import com.rider.app.data.RiderRepository

class RiderApplication : Application() {
  lateinit var repository: RiderRepository
    private set

  override fun onCreate() {
    super.onCreate()
    repository = RiderRepository(this)
  }
}
