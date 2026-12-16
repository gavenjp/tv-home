package com.tvhome.launcher

import android.app.Activity
import android.os.Bundle
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.TextView

/** Grid of every installed app, alphabetical, 6 across. */
class AllAppsActivity : Activity() {

    private lateinit var backdrop: BackdropView
    private lateinit var grid: GridLayout
    private lateinit var currentName: TextView
    private lateinit var count: TextView
    private var shownFor: List<AppEntry>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_all_apps)
        backdrop = findViewById(R.id.backdrop)
        grid = findViewById(R.id.grid)
        currentName = findViewById(R.id.current_name)
        count = findViewById(R.id.count)
        findViewById<ImageButton>(R.id.btn_back).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        AppRepository.load(this) { list ->
            if (list !== shownFor) build(list)
        }
    }

    private fun build(list: List<AppEntry>) {
        shownFor = list
        grid.removeAllViews()
        count.text = getString(R.string.n_apps, list.size)
        val w = dp(122f)
        val h = dp(69f)
        val m = dp(9f)
        for (app in list) {
            val tile = TileView(this)
            tile.bindApp(app)
            tile.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    currentName.text = app.label
                    backdrop.animateTo(app.glow)
                }
            }
            tile.setOnClickListener { Launch.app(this, app.packageName) }
            val lp = GridLayout.LayoutParams()
            lp.width = w
            lp.height = h
            lp.setMargins(m, m, m, m)
            grid.addView(tile, lp)
        }
        grid.getChildAt(0)?.requestFocus()
    }
}
