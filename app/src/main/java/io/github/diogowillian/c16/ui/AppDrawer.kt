package io.github.diogowillian.c16.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Full-screen grid of installed apps. In "pick" mode a tap returns the
 * package instead of opening it (used to assign apps to the crystal buttons).
 */
class AppDrawer(context: Context) : FrameLayout(context) {

    private val d = resources.displayMetrics.density
    private val title = TextView(context)
    private val grid = GridView(context)
    private var apps: List<ResolveInfo> = emptyList()
    private var onPick: ((String) -> Unit)? = null

    val isShowing get() = visibility == View.VISIBLE

    init {
        setBackgroundColor(0xF2060A0D.toInt())
        visibility = View.GONE
        isClickable = true
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        title.apply {
            textSize = 22f; setTextColor(0xFFFFFFFF.toInt()); typeface = Typeface.DEFAULT_BOLD
            val p = (16 * d).toInt(); setPadding(p, p, p, p / 2)
        }
        col.addView(title)
        grid.apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = (110 * d).toInt()
            verticalSpacing = (12 * d).toInt()
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            val p = (12 * d).toInt(); setPadding(p, 0, p, p)
            clipToPadding = false
        }
        col.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val close = TextView(context).apply {
            text = "Fechar"; textSize = 18f; gravity = Gravity.CENTER
            setTextColor(0xFF12E0FF.toInt()); minHeight = (52 * d).toInt()
            setOnClickListener { hide() }
        }
        col.addView(close, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(col)
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(i: Int) = apps[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: ViewGroup?): View {
                val v = (convert as? LinearLayout) ?: LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    val p = (6 * d).toInt(); setPadding(p, p, p, p)
                    addView(ImageView(context), LinearLayout.LayoutParams((56 * d).toInt(), (56 * d).toInt()))
                    addView(TextView(context).apply {
                        setTextColor(0xFFDDE8EE.toInt()); textSize = 13f; gravity = Gravity.CENTER
                        maxLines = 2
                    })
                }
                val pm = context.packageManager
                (v.getChildAt(0) as ImageView).setImageDrawable(apps[i].loadIcon(pm))
                (v.getChildAt(1) as TextView).text = apps[i].loadLabel(pm)
                return v
            }
        }
        grid.setOnItemClickListener { _, _, i, _ ->
            val pkg = apps[i].activityInfo.packageName
            val pick = onPick
            hide()
            if (pick != null) pick(pkg) else launch(context, pkg)
        }
    }

    fun show(pickFor: String? = null, onPick: ((String) -> Unit)? = null) {
        this.onPick = onPick
        title.text = if (pickFor != null) "Escolha o app para: $pickFor" else "Aplicativos"
        val pm = context.packageManager
        apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        (grid.adapter as BaseAdapter).notifyDataSetChanged()
        visibility = View.VISIBLE
    }

    fun hide() { visibility = View.GONE; onPick = null }

    companion object {
        fun launch(ctx: Context, pkg: String): Boolean {
            val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try { ctx.startActivity(i); true } catch (e: Exception) { false }
        }
    }
}
