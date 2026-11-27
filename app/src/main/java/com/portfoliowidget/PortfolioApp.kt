package com.portfoliowidget

import android.app.Application
import com.portfoliowidget.data.RefreshScheduler

class PortfolioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RefreshScheduler.schedulePeriodic(this)
    }
}
