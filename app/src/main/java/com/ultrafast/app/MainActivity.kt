package com.ultrafast.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.switchmaterial.SwitchMaterial
import com.ultrafast.app.core.StateStore
import com.ultrafast.app.core.TargetApp
import com.ultrafast.app.overlay.FloatingOverlayService

class MainActivity : AppCompatActivity() {

    private var bindingUi = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        StateStore.load(this)
        wireHomeScreen()
        renderHomeScreen()
    }

    override fun onResume() {
        super.onResume()
        StateStore.load(this)
        renderHomeScreen()
        syncFloatingService()
    }

    private fun wireHomeScreen() {
        val swMaster = findViewById<SwitchMaterial>(R.id.switchMaster)
        val swMonitor = findViewById<SwitchMaterial>(R.id.switchMonitor)
        val swBoost = findViewById<SwitchMaterial>(R.id.switchBoost)
        val cbOla = findViewById<CheckBox>(R.id.cbOla)
        val cbUber = findViewById<CheckBox>(R.id.cbUber)
        val cbRapido = findViewById<CheckBox>(R.id.cbRapido)

        swMaster.setOnCheckedChangeListener { _, checked ->
            if (bindingUi) return@setOnCheckedChangeListener
            StateStore.updateState(this) { it.copy(masterSwitchOn = checked) }
            syncFloatingService()
        }

        swMonitor.setOnCheckedChangeListener { _, checked ->
            if (bindingUi) return@setOnCheckedChangeListener
            StateStore.updateState(this) { it.copy(monitorModeOn = checked) }
            syncFloatingService()
        }

        swBoost.setOnCheckedChangeListener { _, checked ->
            if (bindingUi) return@setOnCheckedChangeListener
            StateStore.updateState(this) { it.copy(boostModeOn = checked) }
            syncFloatingService()
        }

        val onAppToggle = { _: Any, _: Boolean ->
            if (!bindingUi) {
                val chosen = mutableSetOf<TargetApp>().apply {
                    if (cbOla.isChecked) add(TargetApp.OLA)
                    if (cbUber.isChecked) add(TargetApp.UBER)
                    if (cbRapido.isChecked) add(TargetApp.RAPIDO)
                }
                StateStore.updateState(this) { it.copy(selectedApps = chosen) }
            }
        }
        cbOla.setOnCheckedChangeListener(onAppToggle)
        cbUber.setOnCheckedChangeListener(onAppToggle)
        cbRapido.setOnCheckedChangeListener(onAppToggle)

        findViewById<Button>(R.id.btnFinishTripHome).setOnClickListener {
            StateStore.updateState(this) { it.copy(tripActive = false) }
            syncFloatingService()
        }

        findViewById<Button>(R.id.btnOpenRuleBook).setOnClickListener {
            startActivity(Intent(this, RuleBookActivity::class.java))
        }

        findViewById<Button>(R.id.btnOpenActivity).setOnClickListener {
            startActivity(Intent(this, ActivityLogActivity::class.java))
        }
    }

    private fun renderHomeScreen() {
        bindingUi = true
        val st = StateStore.getState()
        findViewById<SwitchMaterial>(R.id.switchMaster).isChecked = st.masterSwitchOn
        findViewById<SwitchMaterial>(R.id.switchMonitor).isChecked = st.monitorModeOn
        findViewById<SwitchMaterial>(R.id.switchBoost).isChecked = st.boostModeOn
        findViewById<TextView>(R.id.tvAcceptedCount).text = "Accepted: ${st.acceptedCount}"
        findViewById<TextView>(R.id.tvRejectedCount).text = "Rejected: ${st.rejectedCount}"
        findViewById<CheckBox>(R.id.cbOla).isChecked = TargetApp.OLA in st.selectedApps
        findViewById<CheckBox>(R.id.cbUber).isChecked = TargetApp.UBER in st.selectedApps
        findViewById<CheckBox>(R.id.cbRapido).isChecked = TargetApp.RAPIDO in st.selectedApps
        bindingUi = false
    }

    private fun syncFloatingService() {
        val st = StateStore.getState()
        val intent = Intent(this, FloatingOverlayService::class.java)
        if (st.floatingButtonOn && Settings.canDrawOverlays(this)) {
            startService(intent)
        } else {
            stopService(intent)
        }
    }
}
