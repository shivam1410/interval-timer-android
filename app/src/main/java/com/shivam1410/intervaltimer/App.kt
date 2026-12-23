package com.shivam1410.intervaltimer

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Library.init(this)
        OwnStretches.init(this)
        Habits.init(this)
        Cues.init(this)
        Routines.init(this)
        TogglSync.init(this)
        FigureAi.init(this)
        DeviceCalendar.init(this)
        IconStyle.init(this)
        Timer.init(this)
        Media.init(this)
        History.init(this)
        Drive.init(this)
        Nudges.init(this)
    }
}
