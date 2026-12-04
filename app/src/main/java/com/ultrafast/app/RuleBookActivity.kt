package com.ultrafast.app

import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.switchmaterial.SwitchMaterial
import com.ultrafast.app.core.AreaRuleItem
import com.ultrafast.app.core.StateStore
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

class RuleBookActivity : AppCompatActivity() {

    private var goToList: MutableList<AreaRuleItem> = mutableListOf()
    private var noPickupList: MutableList<AreaRuleItem> = mutableListOf()
    private var noDropList: MutableList<AreaRuleItem> = mutableListOf()

    private var goToExpanded = false
    private var noPickupExpanded = false
    private var noDropExpanded = false

    private var syncingSliderText = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rule_book)

        val st = StateStore.load(this)
        goToList = st.goToAreas.toMutableList()
        noPickupList = st.noPickupAreas.toMutableList()
        noDropList = st.noDropAreas.toMutableList()

        val switchGoToMode = findViewById<SwitchMaterial>(R.id.switchGoToMode)
        val switchFloating = findViewById<SwitchMaterial>(R.id.switchFloatingButton)
        val switchScreenOff = findViewById<SwitchMaterial>(R.id.switchScreenOffAccept)

        switchGoToMode.isChecked = st.goToModeOn
        switchFloating.isChecked = st.floatingButtonOn
        switchScreenOff.isChecked = st.screenOffAcceptOn

        val etMinTrip = findViewById<EditText>(R.id.etMinTripKm)
        val seekMinTrip = findViewById<SeekBar>(R.id.seekMinTripKm)
        val etMaxTrip = findViewById<EditText>(R.id.etMaxTripKm)
        val seekMaxTrip = findViewById<SeekBar>(R.id.seekMaxTripKm)
        val etMaxPickup = findViewById<EditText>(R.id.etMaxPickupKm)
        val seekMaxPickup = findViewById<SeekBar>(R.id.seekMaxPickupKm)

        bindStepPair(etMinTrip, seekMinTrip, st.minTripKm, 0.0, 10.0)
        bindStepPair(etMaxTrip, seekMaxTrip, st.maxTripKm, 0.0, 200.0)
        bindStepPair(etMaxPickup, seekMaxPickup, st.maxPickupKm, 0.0, 10.0)

        val containerGoTo = findViewById<LinearLayout>(R.id.containerGoToAreas)
        val containerNoPickup = findViewById<LinearLayout>(R.id.containerNoPickupAreas)
        val containerNoDrop = findViewById<LinearLayout>(R.id.containerNoDropAreas)

        val btnToggleGoTo = findViewById<Button>(R.id.btnToggleGoToExpand)
        val btnToggleNoPickup = findViewById<Button>(R.id.btnToggleNoPickupExpand)
        val btnToggleNoDrop = findViewById<Button>(R.id.btnToggleNoDropExpand)

        fun refreshAllLists() {
            renderAreaSection(containerGoTo, goToList, goToExpanded) { refreshAllLists() }
            renderAreaSection(containerNoPickup, noPickupList, noPickupExpanded) { refreshAllLists() }
            renderAreaSection(containerNoDrop, noDropList, noDropExpanded) { refreshAllLists() }
            btnToggleGoTo.text = if (goToExpanded) "View Hide" else "View More"
            btnToggleNoPickup.text = if (noPickupExpanded) "View Hide" else "View More"
            btnToggleNoDrop.text = if (noDropExpanded) "View Hide" else "View More"
        }

        findViewById<Button>(R.id.btnAddGoToArea).setOnClickListener {
            showAddAreaDialog("Add Go-To Area") { name ->
                goToList.add(AreaRuleItem(UUID.randomUUID().toString(), name, true))
                refreshAllLists()
            }
        }
        findViewById<Button>(R.id.btnAddNoPickupArea).setOnClickListener {
            showAddAreaDialog("Add No Pickup Area") { name ->
                noPickupList.add(AreaRuleItem(UUID.randomUUID().toString(), name, true))
                refreshAllLists()
            }
        }
        findViewById<Button>(R.id.btnAddNoDropArea).setOnClickListener {
            showAddAreaDialog("Add No Drop / Blocked Area") { name ->
                noDropList.add(AreaRuleItem(UUID.randomUUID().toString(), name, true))
                refreshAllLists()
            }
        }

        btnToggleGoTo.setOnClickListener { goToExpanded = !goToExpanded; refreshAllLists() }
        btnToggleNoPickup.setOnClickListener { noPickupExpanded = !noPickupExpanded; refreshAllLists() }
        btnToggleNoDrop.setOnClickListener { noDropExpanded = !noDropExpanded; refreshAllLists() }

        refreshAllLists()

        findViewById<Button>(R.id.btnSaveRuleBook).setOnClickListener {
            val minVal = parseClampedStep(etMinTrip.text.toString(), 0.0, 10.0)
            val maxVal = parseClampedStep(etMaxTrip.text.toString(), 0.0, 200.0)
            val pickVal = parseClampedStep(etMaxPickup.text.toString(), 0.0, 10.0)

            StateStore.updateState(this) { prev ->
                prev.copy(
                    goToModeOn = switchGoToMode.isChecked,
                    floatingButtonOn = switchFloating.isChecked,
                    screenOffAcceptOn = switchScreenOff.isChecked,
                    minTripKm = minVal,
                    maxTripKm = maxVal,
                    maxPickupKm = pickVal,
                    goToAreas = goToList.toList(),
                    noPickupAreas = noPickupList.toList(),
                    noDropAreas = noDropList.toList()
                )
            }
            finish()
        }
    }

    private fun parseClampedStep(raw: String, min: Double, max: Double): Double {
        val parsed = raw.trim().toDoubleOrNull() ?: min
        val clamped = parsed.coerceIn(min, max)
        return ((clamped * 10.0).roundToInt() / 10.0)
    }

    private fun formatStep(value: Double): String {
        return String.format(Locale.US, "%.1f", value)
    }

    private fun bindStepPair(
        editText: EditText,
        seekBar: SeekBar,
        initial: Double,
        min: Double,
        max: Double
    ) {
        val initStep = ((initial.coerceIn(min, max) * 10.0).roundToInt())
        seekBar.progress = initStep
        editText.setText(formatStep(initStep / 10.0))

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || syncingSliderText) return
                syncingSliderText = true
                val valStep = (progress / 10.0).coerceIn(min, max)
                editText.setText(formatStep(valStep))
                syncingSliderText = false
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (syncingSliderText) return
                val num = s?.toString()?.toDoubleOrNull() ?: return
                syncingSliderText = true
                val clamped = num.coerceIn(min, max)
                seekBar.progress = (clamped * 10.0).roundToInt()
                syncingSliderText = false
            }
        })
    }

    private fun showAddAreaDialog(title: String, onAdded: (String) -> Unit) {
        val input = EditText(this).apply {
            hint = "Enter area name"
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton("Add") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) onAdded(text)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderAreaSection(
        container: LinearLayout,
        items: MutableList<AreaRuleItem>,
        expanded: Boolean,
        onMutated: () -> Unit
    ) {
        container.removeAllViews()
        val visible = if (expanded) items else items.take(3)
        visible.forEachIndexed { idx, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 6, 0, 6)
            }
            val tv = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = item.name
                setTextColor(0xFFF8FAFC.toInt())
            }
            val btnDelete = Button(this).apply {
                text = "✕"
                setOnClickListener {
                    val realIndex = items.indexOfFirst { it.id == item.id }
                    if (realIndex >= 0) items.removeAt(realIndex)
                    onMutated()
                }
            }
            val swItem = SwitchMaterial(this).apply {
                isChecked = item.enabled
                setOnCheckedChangeListener { _, isChecked ->
                    val realIndex = items.indexOfFirst { it.id == item.id }
                    if (realIndex >= 0) {
                        items[realIndex] = items[realIndex].copy(enabled = isChecked)
                    }
                }
            }
            row.addView(tv)
            row.addView(btnDelete)
            row.addView(swItem)
            container.addView(row)
        }
    }
}
