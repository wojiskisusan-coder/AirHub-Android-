package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.data.ForegroundAppState
import com.example.notifications.NotificationChannels
import com.example.worker.UnreadCatchUpScheduler

class AirHubApplication : Application() {
    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        UnreadCatchUpScheduler.ensureHourlyScheduled(this)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount += 1
                ForegroundAppState.setAppForeground(startedActivityCount > 0)
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                ForegroundAppState.setAppForeground(startedActivityCount > 0)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
