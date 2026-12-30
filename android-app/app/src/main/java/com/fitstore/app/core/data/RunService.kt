package com.fitstore.app.core.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.fitstore.app.MainActivity
import com.fitstore.app.R
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.km
import com.fitstore.app.core.model.LiveRun
import com.fitstore.app.core.model.RunPhase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Shows a notification during a run. With it, Android lets GPS carry on while the phone is in a pocket. */
@AndroidEntryPoint
class RunService : Service() {
    @Inject lateinit var runs: RunRepository
    @Inject @AppScope lateinit var scope: CoroutineScope
    private var showing: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Run in progress", NotificationManager.IMPORTANCE_LOW))
        try {
            ServiceCompat.startForeground(this, ID, notice(runs.live.value), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (e: RuntimeException) {
            Log.w("Runs", "The run only records while the app is open", e)
            stopSelf()
            return START_NOT_STICKY
        }
        showing?.cancel()
        showing = scope.launch {
            var shownAt = -1
            var phase = RunPhase.Running
            runs.live.collect { run ->
                if (run.phase == RunPhase.Idle) {
                    ServiceCompat.stopForeground(this@RunService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else if (run.phase != phase || run.seconds / 5 != shownAt) {
                    phase = run.phase
                    shownAt = run.seconds / 5
                    manager.notify(ID, notice(run))
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        showing?.cancel()
        super.onDestroy()
    }

    private fun notice(run: LiveRun): Notification = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_run)
        .setContentTitle(if (run.phase == RunPhase.Paused) "Run paused" else "Run in progress")
        .setContentText("${km(run.meters.toInt())} km in ${clock(run.seconds)}")
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_WORKOUT)
        .build()

    private companion object {
        const val CHANNEL = "run"
        const val ID = 1
    }
}
