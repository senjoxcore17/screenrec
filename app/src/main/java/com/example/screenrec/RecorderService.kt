package com.example.screenrec

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.service.quicksettings.TileService
import android.view.WindowManager
import android.widget.Toast

class RecorderService : Service() {

    companion object {
        @Volatile var isRecording = false
    }

    private var projection: MediaProjection? = null
    private var vDisplay: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var fileUri: Uri? = null
    private var running = false

    private fun refreshTile() {
        TileService.requestListeningState(
            this,
            ComponentName(this, RecordTileService::class.java)
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == "STOP") {
            stopRecording()
            stopSelf()
            return START_NOT_STICKY
        }
        showNotification()
        val code = intent.getIntExtra("code", 0)
        @Suppress("DEPRECATION")
        val data = intent.getParcelableExtra<Intent>("data")
        val q = intent.getIntExtra("q", 720)
        val fps = intent.getIntExtra("fps", 60)
        try {
                        startRecording(code, data!!, q, fps)
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            stopRecording()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun showNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("rec", "Recording", NotificationManager.IMPORTANCE_LOW)
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, RecorderService::class.java).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val action = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_pause),
            "Stop",
            stopIntent
        ).build()
        val n = Notification.Builder(this, "rec")
            .setContentTitle("Screen recording chal rahi hai")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .addAction(action)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, n)
        }
    }

    private fun startRecording(code: Int, data: Intent, q: Int, fps: Int) {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(code, data)
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopRecording()
                stopSelf()
            }
        }, null)

        val b = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
                val sp = getSharedPreferences("sr", MODE_PRIVATE)
        val target = sp.getInt("res", 720)
        val fpsUse = sp.getInt("fps", 60)
        val hevc = sp.getInt("codec", 264) == 265
        val s = minOf(1f, target.toFloat() / minOf(b.width(), b.height()))
        val w = (b.width() * s).toInt() / 2 * 2
        val h = (b.height() * s).toInt() / 2 * 2
                val bitrate = sp.getInt("mbps", 10) * 1_000_000

                val values = ContentValues()
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, "rec_" + System.currentTimeMillis() + ".mp4")
        values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/ScreenRec")
        values.put(MediaStore.MediaColumns.IS_PENDING, 1)
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
        fileUri = uri
        pfd = contentResolver.openFileDescriptor(uri, "w")

        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
        r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setVideoEncoder(if (hevc) MediaRecorder.VideoEncoder.HEVC else MediaRecorder.VideoEncoder.H264)
        r.setVideoSize(w, h)
        r.setVideoFrameRate(fpsUse)
        r.setVideoEncodingBitRate(bitrate)
        r.setOutputFile(pfd!!.fileDescriptor)
        r.prepare()
        recorder = r

        vDisplay = p.createVirtualDisplay(
            "ScreenRec", w, h, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            r.surface, null, null
        )
        r.start()
        running = true
        isRecording = true
        refreshTile()
    }
    private fun stopRecording() {
        val r = recorder
        recorder = null
        val u = fileUri
        fileUri = null
        val p = projection
        projection = null

        try { if (running) r?.stop() } catch (_: Exception) {}
        running = false
        r?.release()
        vDisplay?.release()
        vDisplay = null
        p?.stop()
        pfd?.close()
        pfd = null
        isRecording = false
        refreshTile()

        if (u != null) {
            val v = ContentValues()
            v.put(MediaStore.MediaColumns.IS_PENDING, 0)
            contentResolver.update(u, v, null, null)
            Toast.makeText(this, "Saved: Movies/ScreenRec", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        stopRecording()
        super.onDestroy()
    }
}
