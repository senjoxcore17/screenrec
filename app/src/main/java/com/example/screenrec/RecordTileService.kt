package com.example.screenrec

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class RecordTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (RecorderService.isRecording) {
            startService(Intent(this, RecorderService::class.java).setAction("STOP"))
        } else {
            val i = Intent(this, CaptureActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                val pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE)
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(i)
            }
        }
    }

    private fun updateTile() {
        val t = qsTile ?: return
        if (RecorderService.isRecording) {
            t.state = Tile.STATE_ACTIVE
            t.label = "Stop recording"
        } else {
            t.state = Tile.STATE_INACTIVE
            t.label = "Screen Rec"
        }
        t.updateTile()
    }
}
