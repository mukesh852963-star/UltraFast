package com.ultrafast.app

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.ultrafast.app.core.RideLogEntry
import com.ultrafast.app.core.StateStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActivityLogActivity : AppCompatActivity() {

    private var showAccepted = true
    private val timeFmt = SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_log)
        StateStore.load(this)

        val btnAccepted = findViewById<Button>(R.id.btnTabAccepted)
        val btnRejected = findViewById<Button>(R.id.btnTabRejected)
        val container = findViewById<LinearLayout>(R.id.containerLogDetails)

        fun renderTab() {
            btnAccepted.alpha = if (showAccepted) 1.0f else 0.6f
            btnRejected.alpha = if (!showAccepted) 1.0f else 0.6f

            val filtered = StateStore.getLogs().filter { it.acceptedDecision == showAccepted }
            container.removeAllViews()

            if (filtered.isEmpty()) {
                val emptyTv = TextView(this).apply {
                    text = if (showAccepted) "No accepted rides logged yet." else "No rejected rides logged yet."
                    setTextColor(0xFF94A3B8.toInt())
                    setPadding(8, 16, 8, 16)
                }
                container.addView(emptyTv)
                return
            }

            filtered.forEach { entry ->
                container.addView(buildDetailCard(entry))
            }
        }

        btnAccepted.setOnClickListener {
            showAccepted = true
            renderTab()
        }

        btnRejected.setOnClickListener {
            showAccepted = false
            renderTab()
        }

        renderTab()
    }

    private fun buildDetailCard(entry: RideLogEntry): TextView {
        val modeText = if (entry.monitorOnly) "MONITOR (Read-Only / 0 Tap)" else "LIVE"
        val delayText = entry.acceptDelayMs?.let { "${it} ms" } ?: "N/A"
        val timeStr = timeFmt.format(Date(entry.timestampMs))
        val statusLabel = if (entry.acceptedDecision) "ACCEPTED" else "REJECTED"

        val details = buildString {
            appendLine("[$statusLabel] ${entry.app.label} | $timeStr")
            appendLine("Mode: $modeText | Read: ${entry.readDurationMs} ms | Delay: $delayText")
            appendLine("Pickup: ${entry.pickupArea} (${entry.pickupKm} km)")
            appendLine("Drop: ${entry.dropArea} (Trip: ${entry.tripKm} km)")
            append("Reason: ${entry.reason}")
        }

        return TextView(this).apply {
            text = details
            setTextColor(0xFFF8FAFC.toInt())
            setBackgroundColor(0xFF1E293B.toInt())
            setPadding(24, 20, 24, 20)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 16
            }
            layoutParams = lp
        }
    }
}
