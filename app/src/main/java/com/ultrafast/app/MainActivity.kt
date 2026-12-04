package com.ultrafast.app

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import com.ultrafast.app.core.StateStore
import com.ultrafast.app.core.TargetApp
import com.ultrafast.app.overlay.FloatingOverlayService

class MainActivity : AppCompatActivity() {

    private enum class RequiredPermissionStep {
        ACCESSIBILITY,
        NOTIFICATIONS,
        OVERLAY,
        USAGE_ACCESS
    }

    private val lockedPackageName = "com.ultrafast.app"
    private val latestAvailableVersionCode = 1
    private val updateDownloadUrl = "https://github.com/mukesh852963-star/UltraFast/actions"
    private val reqNotificationCode = 1001

    private var bindingUi = false
    private var updateDialog: AlertDialog? = null
    private var permissionDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!enforcePackageNameLock()) return

        setContentView(R.layout.activity_main)
        StateStore.load(this)
        wireHomeScreen()
        renderHomeScreen()
        checkMandatoryUpdate()
        promptNextMissingPermission()
    }

    override fun onResume() {
        super.onResume()
        if (!enforcePackageNameLock()) return

        StateStore.load(this)
        renderHomeScreen()
        syncFloatingService()
        checkMandatoryUpdate()
        promptNextMissingPermission()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        renderHomeScreen()
        promptNextMissingPermission()
    }

    private fun enforcePackageNameLock(): Boolean {
        if (packageName != lockedPackageName) {
            AlertDialog.Builder(this)
                .setTitle("Package Name Locked")
                .setMessage("Invalid package: $packageName\nRequired package: $lockedPackageName")
                .setCancelable(false)
                .setPositiveButton("Exit") { _, _ ->
                    finishAffinity()
                }
                .show()
                .apply { setCanceledOnTouchOutside(false) }
            return false
        }
        return true
    }

    private fun checkMandatoryUpdate() {
        val currentVersionCode = try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode
            }
        } catch (_: Exception) {
            1
        }

        if (latestAvailableVersionCode > currentVersionCode) {
            if (updateDialog?.isShowing == true) return
            updateDialog = AlertDialog.Builder(this)
                .setTitle("Update Required")
                .setMessage("A new UltraFast update is available. Please update now to continue.")
                .setCancelable(false)
                .setPositiveButton("Update Now", null)
                .create()
                .apply {
                    setCanceledOnTouchOutside(false)
                    setOnKeyListener { _, _, _ -> true }
                    setOnShowListener {
                        getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateDownloadUrl))
                            startActivity(intent)
                        }
                    }
                    show()
                }
        } else {
            updateDialog?.dismiss()
            updateDialog = null
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(packageName, ignoreCase = true)
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ) ?: ""
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted || enabledListeners.contains(packageName, ignoreCase = true)
    }

    private fun isOverlayEnabled(): Boolean {
        return Settings.canDrawOverlays(this)
    }

    private fun isUsageAccessEnabled(): Boolean {
        return try {
            val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    private fun nextMissingPermission(): RequiredPermissionStep? {
        return when {
            !isAccessibilityEnabled() -> RequiredPermissionStep.ACCESSIBILITY
            !isNotificationAccessEnabled() -> RequiredPermissionStep.NOTIFICATIONS
            !isOverlayEnabled() -> RequiredPermissionStep.OVERLAY
            !isUsageAccessEnabled() -> RequiredPermissionStep.USAGE_ACCESS
            else -> null
        }
    }

    private fun launchPermissionShortcut(step: RequiredPermissionStep) {
        when (step) {
            RequiredPermissionStep.ACCESSIBILITY -> {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            RequiredPermissionStep.NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    ActivityCompat.requestPermissions(
                        this,
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                        reqNotificationCode
                    )
                } else {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
            RequiredPermissionStep.OVERLAY -> {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
            RequiredPermissionStep.USAGE_ACCESS -> {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
    }

    private fun promptNextMissingPermission() {
        val step = nextMissingPermission()
        if (step == null) {
            permissionDialog?.dismiss()
            permissionDialog = null
            return
        }

        permissionDialog?.dismiss()
        permissionDialog = null

        val (title, message) = when (step) {
            RequiredPermissionStep.ACCESSIBILITY ->
                "Accessibility Permission" to "Allow Accessibility Service for UltraFast."
            RequiredPermissionStep.NOTIFICATIONS ->
                "Notification Permission" to "Allow Notification access for UltraFast."
            RequiredPermissionStep.OVERLAY ->
                "Display Overlay Permission" to "Allow Display Over Other Apps for UltraFast."
            RequiredPermissionStep.USAGE_ACCESS ->
                "Usage Access Permission" to "Allow Usage Access for UltraFast."
        }

        permissionDialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Allow") { _, _ ->
                launchPermissionShortcut(step)
            }
            .setNegativeButton("Deny") { _, _ ->
                finishAffinity()
            }
            .create()
            .apply {
                setCanceledOnTouchOutside(false)
                setOnKeyListener { _, _, _ -> true }
                show()
            }
    }

    private fun wireHomeScreen() {
        val swMaster = findViewById<SwitchMaterial>(R.id.switchMaster)
        val swMonitor = findViewById<SwitchMaterial>(R.id.switchMonitor)
        val swBoost = findViewById<SwitchMaterial>(R.id.switchBoost)
        val cbOla = findViewById<CheckBox>(R.id.cbOla)
        val cbUber = findViewById<CheckBox>(R.id.cbUber)
        val cbRapido = findViewById<CheckBox>(R.id.cbRapido)
        val tvPerms = findViewById<TextView>(R.id.tvPermissionsBox)

        tvPerms.setOnClickListener {
            promptNextMissingPermission()
        }

        swMaster.setOnCheckedChangeListener { _, checked ->
            if (bindingUi) return@setOnCheckedChangeListener
            if (nextMissingPermission() != null) {
                promptNextMissingPermission()
                renderHomeScreen()
                return@setOnCheckedChangeListener
            }
            StateStore.updateState(this) { it.copy(masterSwitchOn = checked) }
            syncFloatingService()
        }

        swMonitor.setOnCheckedChangeListener { _, checked ->
            if (bindingUi) return@setOnCheckedChangeListener
            if (nextMissingPermission() != null) {
                promptNextMissingPermission()
                renderHomeScreen()
                return@setOnCheckedChangeListener
            }
            StateStore.updateState(this) { it.copy(monitorModeOn = checked) }
            syncFloatingService()
        }

        swBoost.setOnCheckedChangeListener { _, checked ->
            if (bindingUi) return@setOnCheckedChangeListener
            if (nextMissingPermission() != null) {
                promptNextMissingPermission()
                renderHomeScreen()
                return@setOnCheckedChangeListener
            }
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
            renderHomeScreen()
            syncFloatingService()
        }

        findViewById<Button>(R.id.btnOpenRuleBook).setOnClickListener {
            if (nextMissingPermission() != null) {
                promptNextMissingPermission()
                return@setOnClickListener
            }
            startActivity(Intent(this, RuleBookActivity::class.java))
        }

        findViewById<Button>(R.id.btnOpenActivity).setOnClickListener {
            if (nextMissingPermission() != null) {
                promptNextMissingPermission()
                return@setOnClickListener
            }
            startActivity(Intent(this, ActivityLogActivity::class.java))
        }
    }

    private fun renderHomeScreen() {
        bindingUi = true
        val st = StateStore.getState()
        findViewById<Button>(R.id.btnFinishTripHome).visibility =
            if (st.tripActive) View.VISIBLE else View.GONE
        findViewById<SwitchMaterial>(R.id.switchMaster).isChecked = st.masterSwitchOn
        findViewById<SwitchMaterial>(R.id.switchMonitor).isChecked = st.monitorModeOn
        findViewById<SwitchMaterial>(R.id.switchBoost).isChecked = st.boostModeOn
        findViewById<TextView>(R.id.tvAcceptedCount).text = "Accepted: ${st.acceptedCount}"
        findViewById<TextView>(R.id.tvRejectedCount).text = "Rejected: ${st.rejectedCount}"
        findViewById<CheckBox>(R.id.cbOla).isChecked = TargetApp.OLA in st.selectedApps
        findViewById<CheckBox>(R.id.cbUber).isChecked = TargetApp.UBER in st.selectedApps
        findViewById<CheckBox>(R.id.cbRapido).isChecked = TargetApp.RAPIDO in st.selectedApps

        val p1 = if (isAccessibilityEnabled()) "ON" else "Allow"
        val p2 = if (isNotificationAccessEnabled()) "ON" else "Allow"
        val p3 = if (isOverlayEnabled()) "ON" else "Allow"
        val p4 = if (isUsageAccessEnabled()) "ON" else "Allow"
        findViewById<TextView>(R.id.tvPermissionsBox).text =
            "4 Main Permissions:\n" +
            "1. Accessibility Service: $p1\n" +
            "2. Notifications Access: $p2\n" +
            "3. Display Overlay / Battery: $p3\n" +
            "4. Usage Access: $p4"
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
