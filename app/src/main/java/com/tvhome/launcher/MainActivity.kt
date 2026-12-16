package com.tvhome.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Collections

class MainActivity : Activity() {

    private lateinit var backdrop: BackdropView
    private lateinit var content: LinearLayout
    private lateinit var heroLabel: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroTagline: TextView
    private lateinit var actions: LinearLayout
    private lateinit var btnLeft: Button
    private lateinit var btnRight: Button
    private lateinit var btnReplace: Button
    private lateinit var btnRemove: Button
    private lateinit var btnCancel: Button
    private lateinit var btnAdd: Button
    private lateinit var dock: LinearLayout
    private lateinit var picker: View
    private lateinit var pickerLabel: TextView
    private lateinit var pickerGrid: GridLayout
    private lateinit var pickerCancel: Button

    private var apps: List<AppEntry> = emptyList()
    private var row: MutableList<String> = mutableListOf()
    private var editing = false
    private var selected: Int? = null
    private var pickMode = PICK_NONE
    private var focusKey: String? = null
    private var helperPromptShown = false
    private var receiverRegistered = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            AppRepository.invalidate()
            reload()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        backdrop = findViewById(R.id.backdrop)
        content = findViewById(R.id.content)
        heroLabel = findViewById(R.id.hero_label)
        heroTitle = findViewById(R.id.hero_title)
        heroTagline = findViewById(R.id.hero_tagline)
        actions = findViewById(R.id.actions)
        btnLeft = findViewById(R.id.btn_left)
        btnRight = findViewById(R.id.btn_right)
        btnReplace = findViewById(R.id.btn_replace)
        btnRemove = findViewById(R.id.btn_remove)
        btnCancel = findViewById(R.id.btn_cancel)
        btnAdd = findViewById(R.id.btn_add)
        dock = findViewById(R.id.dock)
        picker = findViewById(R.id.picker)
        pickerLabel = findViewById(R.id.picker_label)
        pickerGrid = findViewById(R.id.picker_grid)
        pickerCancel = findViewById(R.id.picker_cancel)

        findViewById<ImageButton>(R.id.btn_store).setOnClickListener {
            Launch.app(this, "com.android.vending")
        }
        val settingsButton = findViewById<ImageButton>(R.id.btn_settings)
        settingsButton.setOnClickListener { Launch.safely(this, Intent(Settings.ACTION_SETTINGS)) }
        settingsButton.setOnLongClickListener {
            showRestoreDialog()
            true
        }
        val allAppsButton = findViewById<ImageButton>(R.id.btn_all_apps)
        allAppsButton.setOnClickListener {
            startActivity(Intent(this, AllAppsActivity::class.java))
        }

        // Down from the round buttons goes back to the tile you were on, not the nearest one.
        val downToRow = View.OnKeyListener { _, keyCode, event ->
            if (keyCode != KeyEvent.KEYCODE_DPAD_DOWN) return@OnKeyListener false
            if (actions.visibility == View.VISIBLE || btnAdd.visibility == View.VISIBLE) return@OnKeyListener false
            val target = rememberedTile() ?: return@OnKeyListener false
            if (event.action == KeyEvent.ACTION_DOWN) target.requestFocus()
            true
        }
        findViewById<ImageButton>(R.id.btn_store).setOnKeyListener(downToRow)
        settingsButton.setOnKeyListener(downToRow)
        allAppsButton.setOnKeyListener(downToRow)

        btnLeft.setOnClickListener { move(-1) }
        btnRight.setOnClickListener { move(1) }
        btnReplace.setOnClickListener { selected?.let { openPicker(it) } }
        btnRemove.setOnClickListener { removeSelected() }
        btnCancel.setOnClickListener { cancelSelection() }
        btnAdd.setOnClickListener { openPicker(PICK_ADD) }
        pickerCancel.setOnClickListener { closePicker(restoreFocus = true) }

        AppRepository.onColorsUpdated = { onColorsReady() }
        registerPackageReceiver()
        reload()
    }

    override fun onResume() {
        super.onResume()
        if (AppRepository.cached() == null) reload()
        maybeShowHelperPrompt()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Home pressed while already here: close anything open.
        if (picker.visibility == View.VISIBLE) closePicker(restoreFocus = false)
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            unregisterReceiver(packageReceiver)
            receiverRegistered = false
        }
        if (AppRepository.onColorsUpdated != null) AppRepository.onColorsUpdated = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            picker.visibility == View.VISIBLE -> closePicker(restoreFocus = true)
            editing && selected != null -> cancelSelection()
            editing -> exitEdit()
            else -> Unit // This is the home screen: Back stays here.
        }
    }

    // ---------- Loading ----------

    private fun registerPackageReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(packageReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(packageReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun reload() {
        AppRepository.load(this) { list ->
            apps = list
            val saved = RowStore.load(this)
            val wanted = saved ?: Brands.defaultRow(list)
            row = wanted.filter { pkg -> list.any { it.packageName == pkg } }.toMutableList()
            if (saved == null) RowStore.save(this, row)
            if (selected != null && selected!! >= row.size) selected = null
            buildDock()
            if (editing) {
                updateEditHero()
                updateActions()
            }
        }
    }

    private fun find(pkg: String): AppEntry? = apps.firstOrNull { it.packageName == pkg }

    /** The row tile that last had focus (an app or the Edit row tile). */
    private fun rememberedTile(): View? {
        val key = focusKey ?: return null
        for (i in 0 until dock.childCount) {
            val child = dock.getChildAt(i)
            if (child.tag == key) return child
        }
        return null
    }

    private fun onColorsReady() {
        if (editing) return
        val key = focusKey ?: return
        find(key)?.let { backdrop.animateTo(it.glow) }
    }

    // ---------- The row ----------

    private fun buildDock() {
        val wantFocus = focusKey
        dock.removeAllViews()
        val w = dp(125f)
        val h = dp(70f)
        val gap = dp(18f)
        var focusTarget: View? = null

        row.forEachIndexed { index, pkg ->
            val app = find(pkg) ?: return@forEachIndexed
            val tile = TileView(this)
            tile.bindApp(app)
            tile.tag = pkg
            tile.dimmed = editing
            tile.lifted = editing && selected == index
            tile.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    focusKey = pkg
                    if (!editing) showApp(app)
                }
            }
            tile.setOnClickListener {
                if (editing) select(index) else Launch.app(this, pkg)
            }
            val lp = LinearLayout.LayoutParams(w, h)
            lp.marginEnd = gap
            dock.addView(tile, lp)
            if (pkg == wantFocus) focusTarget = tile
        }

        val editTile = TileView(this)
        editTile.tag = EDIT_KEY
        editTile.bindAction(
            if (editing) R.drawable.ic_check else R.drawable.ic_swap,
            getString(if (editing) R.string.done else R.string.edit_row)
        )
        editTile.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                focusKey = EDIT_KEY
                if (!editing) showCustomizeInfo()
            }
        }
        editTile.setOnClickListener { if (editing) exitEdit() else enterEdit() }
        dock.addView(editTile, LinearLayout.LayoutParams(w, h))
        if (wantFocus == EDIT_KEY) focusTarget = editTile

        val pickedSomething = editing && selected != null
        if (picker.visibility != View.VISIBLE && !pickedSomething) {
            val target = focusTarget ?: dock.getChildAt(0)
            target?.requestFocus()
            // Make sure the hero matches even if focus didn't change.
            if (!editing) {
                val app = focusKey?.let { find(it) } ?: row.firstOrNull()?.let { find(it) }
                if (target === editTile) {
                    showCustomizeInfo()
                } else if (app != null) {
                    showApp(app)
                }
            }
        }
    }

    private fun showApp(app: AppEntry) {
        heroLabel.setText(R.string.now_on_your_tv)
        heroTitle.text = app.label
        heroTagline.text = app.tagline
        backdrop.animateTo(app.glow)
    }

    private fun showCustomizeInfo() {
        heroLabel.setText(R.string.your_home_row)
        heroTitle.setText(R.string.customize)
        heroTagline.setText(R.string.customize_info)
        backdrop.animateTo(AppRepository.NEUTRAL)
    }

    // ---------- Edit mode ----------

    private fun enterEdit() {
        editing = true
        selected = null
        focusKey = row.firstOrNull()
        updateEditHero()
        updateActions()
        buildDock()
    }

    private fun exitEdit() {
        editing = false
        selected = null
        RowStore.save(this, row)
        focusKey = EDIT_KEY
        updateActions()
        buildDock()
        showCustomizeInfo()
        Toast.makeText(this, R.string.row_saved, Toast.LENGTH_SHORT).show()
    }

    private fun select(index: Int) {
        selected = if (selected == index) null else index
        focusKey = row.getOrNull(index)
        updateEditHero()
        updateActions()
        buildDock()
        if (selected != null) firstEnabledAction()?.requestFocus()
    }

    private fun cancelSelection() {
        val s = selected ?: return
        selected = null
        focusKey = row.getOrNull(s)
        updateEditHero()
        updateActions()
        buildDock()
    }

    private fun move(direction: Int) {
        val s = selected ?: return
        val t = s + direction
        if (t < 0 || t >= row.size) return
        Collections.swap(row, s, t)
        selected = t
        focusKey = row[t]
        RowStore.save(this, row)
        updateActions()
        buildDock()
        val same = if (direction < 0) btnLeft else btnRight
        val other = if (direction < 0) btnRight else btnLeft
        when {
            same.isEnabled -> same.requestFocus()
            other.isEnabled -> other.requestFocus()
            else -> btnReplace.requestFocus()
        }
    }

    private fun removeSelected() {
        val s = selected ?: return
        if (row.size <= 1) return
        row.removeAt(s)
        selected = null
        focusKey = row.getOrNull(minOf(s, row.size - 1))
        RowStore.save(this, row)
        updateEditHero()
        updateActions()
        buildDock()
    }

    private fun updateEditHero() {
        if (!editing) return
        val s = selected
        val app = s?.let { row.getOrNull(it) }?.let { find(it) }
        heroLabel.setText(R.string.edit_your_row)
        if (app == null) {
            heroTitle.setText(R.string.customize)
            heroTagline.setText(R.string.edit_hint)
            backdrop.animateTo(AppRepository.NEUTRAL)
        } else {
            heroTitle.text = app.label
            heroTagline.setText(R.string.selected_hint)
            backdrop.animateTo(app.glow)
        }
    }

    private fun updateActions() {
        val s = selected
        actions.visibility = if (editing && s != null) View.VISIBLE else View.GONE
        val canAdd = editing && s == null && row.size < 5 && apps.any { it.packageName !in row }
        btnAdd.visibility = if (canAdd) View.VISIBLE else View.GONE
        setEnabledLook(btnLeft, s != null && s > 0)
        setEnabledLook(btnRight, s != null && s < row.size - 1)
        setEnabledLook(btnRemove, row.size > 1)
    }

    private fun setEnabledLook(button: Button, on: Boolean) {
        button.isEnabled = on
        button.isFocusable = on
        button.alpha = if (on) 1f else 0.35f
    }

    private fun firstEnabledAction(): View? =
        listOf(btnLeft, btnRight, btnReplace, btnRemove, btnCancel).firstOrNull { it.isEnabled }

    // ---------- App picker (Replace / Add) ----------

    private fun openPicker(mode: Int) {
        pickMode = mode
        pickerLabel.text = if (mode >= 0) {
            val name = row.getOrNull(mode)?.let { find(it) }?.label ?: ""
            getString(R.string.replace_x, name.uppercase())
        } else {
            getString(R.string.add_to_your_row)
        }
        pickerGrid.removeAllViews()
        val w = dp(122f)
        val h = dp(69f)
        val m = dp(9f)
        var first: View? = null
        for (app in apps) {
            if (app.packageName in row) continue
            val tile = TileView(this)
            tile.bindApp(app)
            tile.setOnClickListener { choose(app.packageName) }
            val lp = GridLayout.LayoutParams()
            lp.width = w
            lp.height = h
            lp.setMargins(m, m, m, m)
            pickerGrid.addView(tile, lp)
            if (first == null) first = tile
        }
        content.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        picker.visibility = View.VISIBLE
        (first ?: pickerCancel).requestFocus()
    }

    private fun choose(pkg: String) {
        val mode = pickMode
        if (mode >= 0 && mode < row.size) {
            row[mode] = pkg
        } else if (mode == PICK_ADD && row.size < 5) {
            row.add(pkg)
        }
        selected = null
        focusKey = pkg
        RowStore.save(this, row)
        closePicker(restoreFocus = false)
        updateEditHero()
        updateActions()
        buildDock()
    }

    private fun closePicker(restoreFocus: Boolean) {
        picker.visibility = View.GONE
        pickMode = PICK_NONE
        pickerGrid.removeAllViews()
        content.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        if (restoreFocus) {
            if (selected != null) btnReplace.requestFocus()
            else if (btnAdd.visibility == View.VISIBLE) btnAdd.requestFocus()
            else dock.getChildAt(0)?.requestFocus()
        }
    }

    // ---------- Setup and restore ----------

    private fun maybeShowHelperPrompt() {
        if (helperPromptShown || Helper.isEnabled(this)) return
        helperPromptShown = true
        AlertDialog.Builder(this)
            .setTitle(R.string.helper_prompt_title)
            .setMessage(R.string.helper_prompt_body)
            .setPositiveButton(R.string.open_settings) { _, _ ->
                Launch.safely(this, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(R.string.not_now, null)
            .show()
    }

    private fun showRestoreDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.restore_title)
            .setMessage(R.string.restore_body)
            .setPositiveButton(R.string.open_accessibility) { _, _ ->
                Launch.safely(this, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    companion object {
        private const val PICK_NONE = -1
        private const val PICK_ADD = -2
        private const val EDIT_KEY = "__edit__"
    }
}
