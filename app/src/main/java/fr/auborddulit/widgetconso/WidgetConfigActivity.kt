package fr.auborddulit.widgetconso

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.auborddulit.kit.base.R as KitR

/**
 * Réglage du widget, au modèle commun du kit graphisme : aperçu, contenu, apparence, bouton.
 * S'ouvre depuis l'app, à l'ajout du widget (Android < 12) ou par appui long sur le widget (Android 12+).
 * Chaque changement s'applique tout de suite au widget et à l'aperçu.
 */
class WidgetConfigActivity : AppCompatActivity() {
    private lateinit var p: Prefs
    private lateinit var preview: FrameLayout
    private lateinit var bytelPicker: LineColorPicker
    private lateinit var redPicker: LineColorPicker

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_widget_config)
        p = Prefs(this)

        // Lancé par le lanceur pour un nouveau widget : on valide d'emblée (réglages par défaut si on quitte)
        val widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val nouveau = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        findViewById<NestedScrollView>(R.id.scroll).padForSystemBars()
        findViewById<MaterialButton>(R.id.btn_done).apply {
            setText(if (nouveau) KitR.string.kit_ajouter_widget else R.string.rw_enregistrer)
            setOnClickListener { finish() }
        }
        preview = findViewById(R.id.widget_preview)

        // --- Contenu : chiffres
        val format = findViewById<MaterialButtonToggleGroup>(R.id.format_group)
        format.check(
            when (p.widgetFormat) {
                NumberFormat.USED -> R.id.fmt_used
                NumberFormat.REMAINING -> R.id.fmt_remaining
                NumberFormat.PERCENT -> R.id.fmt_percent
            }
        )
        format.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            p.widgetFormat = when (id) {
                R.id.fmt_remaining -> NumberFormat.REMAINING
                R.id.fmt_percent -> NumberFormat.PERCENT
                else -> NumberFormat.USED
            }
            applyChanges()
        }

        // --- Contenu : deuxième nombre (4 choix : une ligne qui ouvre une liste)
        val seconds = listOf(
            Choice(SecondNumber.MARGIN, R.string.rw_deuxieme_marge, R.string.rw_deuxieme_marge_aide),
            Choice(SecondNumber.PER_DAY, R.string.rw_deuxieme_jour, R.string.rw_deuxieme_jour_aide),
            Choice(SecondNumber.DAYS, R.string.rw_deuxieme_jours, R.string.rw_deuxieme_jours_aide),
            Choice(SecondNumber.NONE, R.string.rw_aucun, R.string.rw_deuxieme_aucun_aide),
        )
        bindChoiceRow(R.id.row_second, R.id.second_value, R.id.second_hint, R.string.rw_deuxieme, seconds,
            current = { p.secondNumber }) { p.secondNumber = it; applyChanges() }

        // --- Contenu : temps écoulé du forfait
        val times = listOf(
            Choice(TimeMarker.TICK, R.string.rw_temps_repere, R.string.rw_temps_repere_aide),
            Choice(TimeMarker.BAR, R.string.rw_temps_barre, R.string.rw_temps_barre_aide),
            Choice(TimeMarker.TINT, R.string.rw_temps_teinte, R.string.rw_temps_teinte_aide),
            Choice(TimeMarker.NONE, R.string.rw_aucun, R.string.rw_temps_aucun_aide),
        )
        bindChoiceRow(R.id.row_time, R.id.time_value, R.id.time_hint, R.string.rw_temps, times,
            current = { p.timeMarker }) { p.timeMarker = it; applyChanges() }

        // --- Apparence : fond
        val fond = findViewById<MaterialButtonToggleGroup>(R.id.fond_group)
        fond.check(
            when (p.widgetBackground) {
                WidgetBackground.OPAQUE -> R.id.fond_opaque
                WidgetBackground.SEMI -> R.id.fond_semi
                WidgetBackground.TRANSPARENT -> R.id.fond_transparent
            }
        )
        fond.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            p.widgetBackground = when (id) {
                R.id.fond_semi -> WidgetBackground.SEMI
                R.id.fond_transparent -> WidgetBackground.TRANSPARENT
                else -> WidgetBackground.OPAQUE
            }
            applyChanges()
        }

        // --- Apparence : une couleur par ligne (deux lignes peuvent avoir la même)
        bytelPicker = LineColorPicker(
            findViewById(R.id.bytel_swatches), findViewById(R.id.bytel_hex_box), findViewById(R.id.bytel_hex),
            p.bytelLineColor, p.bytelColor,
            onChoice = { p.bytelLineColor = it; applyChanges() },
            onCustom = { p.bytelColor = it; applyChanges() },
        )
        redPicker = LineColorPicker(
            findViewById(R.id.red_swatches), findViewById(R.id.red_hex_box), findViewById(R.id.red_hex),
            p.redLineColor, p.redColor,
            onChoice = { p.redLineColor = it; applyChanges() },
            onCustom = { p.redColor = it; applyChanges() },
        )
        findViewById<TextView>(R.id.color_hint).setText(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) KitR.string.kit_accent_aide_systeme
            else KitR.string.kit_accent_aide_sans_systeme
        )

        // --- Noms et actualisation
        bindName(R.id.bytel_name_input, p.bytelName.takeIf { it != "Bouygues" } ?: "") { p.bytelName = it }
        bindName(R.id.red_name_input, p.redName.takeIf { it != "RED" } ?: "") { p.redName = it }
        val refreshes = listOf(
            Choice(30, R.string.rw_actualisation_30), Choice(60, R.string.rw_actualisation_60),
            Choice(180, R.string.rw_actualisation_180), Choice(360, R.string.rw_actualisation_360),
        )
        bindChoiceRow(R.id.row_refresh, R.id.refresh_value, null, R.string.rw_actualisation, refreshes,
            current = { p.refreshMinutes }) {
            p.refreshMinutes = it
            RefreshWorker.schedule(this)
        }

        updateTitles()
        renderPreview()
    }

    /** Un choix d'une liste : sa valeur, son nom, et la phrase d'aide affichée sous la ligne. */
    private data class Choice<T>(val value: T, @StringRes val label: Int, @StringRes val hint: Int? = null)

    /** Ligne « titre … valeur › » qui ouvre une liste à choix unique, avec l'aide du choix en dessous. */
    private fun <T> bindChoiceRow(
        rowId: Int, valueId: Int, hintId: Int?, @StringRes title: Int,
        choices: List<Choice<T>>, current: () -> T, onPick: (T) -> Unit,
    ) {
        val value = findViewById<TextView>(valueId)
        val hint = hintId?.let { findViewById<TextView>(it) }
        fun show() {
            val c = choices.firstOrNull { it.value == current() } ?: choices.first()
            value.setText(c.label)
            if (hint != null) {
                if (c.hint != null) { hint.setText(c.hint); hint.visibility = View.VISIBLE } else hint.visibility = View.GONE
            }
        }
        show()
        findViewById<View>(rowId).setOnClickListener {
            val selected = choices.indexOfFirst { it.value == current() }.coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setSingleChoiceItems(choices.map { getString(it.label) }.toTypedArray(), selected) { dialog, which ->
                    onPick(choices[which].value)
                    show()
                    dialog.dismiss()
                }
                .show()
        }
    }

    /** Les titres des rangées de couleurs suivent les noms affichés des lignes. */
    private fun updateTitles() {
        findViewById<TextView>(R.id.bytel_color_title).text = p.bytelName
        findViewById<TextView>(R.id.red_color_title).text = p.redName
    }

    private fun bindName(id: Int, initial: String, save: (String) -> Unit) {
        val field = findViewById<EditText>(id)
        field.setText(initial)
        field.addTextChangedListener(object : SimpleWatcher() {
            override fun afterTextChanged(s: Editable?) {
                save(s?.toString() ?: "")
                updateTitles()
                applyChanges()
            }
        })
    }

    private fun applyChanges() {
        ConsoWidgetProvider.updateAll(this)
        renderPreview()
    }

    private fun renderPreview() = WidgetPreview.render(this, preview)
}

/** Affiche le vrai widget (mêmes RemoteViews) dans un écran de l'app. */
object WidgetPreview {
    fun render(activity: AppCompatActivity, container: FrameLayout) {
        try {
            val rv = WidgetRenderer.build(activity, expanded = false, refreshing = false)
            val view = rv.apply(activity.applicationContext, container)
            container.removeAllViews()
            container.addView(view)
        } catch (e: Exception) {
            container.removeAllViews()
        }
    }
}

abstract class SimpleWatcher : TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
}

/**
 * Rangée de pastilles du kit graphisme pour une ligne du widget : Système, les 6 accents, puis Perso.
 * Perso affiche un champ #RRGGBB. Chaque pastille se touche sur toute la hauteur de la rangée (48 dp).
 */
class LineColorPicker(
    private val row: LinearLayout,
    private val hexBox: View,
    private val hex: EditText,
    initial: LineColor,
    initialCustom: Int,
    private val onChoice: (LineColor) -> Unit,
    private val onCustom: (Int) -> Unit,
) {
    private val ctx = row.context
    private val density = ctx.resources.displayMetrics.density
    private var current = initial
    private var custom = initialCustom
    private var updating = false
    private val items = mutableListOf<Pair<LineColor, Pair<FrameLayout, View>>>()

    private val names = mapOf(
        LineColor.SYSTEME to KitR.string.kit_accent_systeme, LineColor.SARCELLE to KitR.string.kit_accent_sarcelle,
        LineColor.BLEU to KitR.string.kit_accent_bleu, LineColor.PRUNE to KitR.string.kit_accent_prune,
        LineColor.CUIVRE to KitR.string.kit_accent_cuivre, LineColor.OCRE to KitR.string.kit_accent_ocre,
        LineColor.VERT to KitR.string.kit_accent_vert, LineColor.PERSO to KitR.string.kit_accent_perso,
    )

    init {
        val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        for (choice in LineColor.entries) {
            val cell = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                isClickable = true
                isFocusable = true
                contentDescription = ctx.getString(names.getValue(choice))
                setOnClickListener { pick(choice) }
            }
            // Le rond sélectionné reçoit un anneau à la couleur du texte
            val ring = View(ctx).apply { layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER) }
            cell.addView(ring)
            val dot: View = when (choice) {
                LineColor.SYSTEME, LineColor.PERSO -> ImageView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
                    scaleType = ImageView.ScaleType.CENTER
                    setImageResource(if (choice == LineColor.SYSTEME) R.drawable.ic_palette else R.drawable.ic_crayon)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setStroke(dp(1.5f), ctx.getColor(KitR.color.kit_texte_attenue))
                        if (choice == LineColor.PERSO) setStroke(dp(1.5f), ctx.getColor(KitR.color.kit_texte_attenue), dp(3f).toFloat(), dp(3f).toFloat())
                    }
                }
                else -> View(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(WidgetRenderer.lineColor(ctx, choice, 0, night))
                    }
                }
            }
            cell.addView(dot)
            ViewCompat.setAccessibilityDelegate(cell, object : AccessibilityDelegateCompat() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = "android.widget.RadioButton"
                    info.isCheckable = true
                    info.isChecked = choice == current
                }
            })
            row.addView(cell)
            items += choice to (cell to ring)
        }
        hex.addTextChangedListener(object : SimpleWatcher() {
            override fun afterTextChanged(s: Editable?) {
                if (updating) return
                val t = s?.toString()?.trim()?.removePrefix("#") ?: return
                if (t.length == 6) t.toLongOrNull(16)?.let {
                    custom = (0xFF000000 or it).toInt()
                    onCustom(custom)
                }
            }
        })
        refresh()
    }

    private fun pick(choice: LineColor) {
        current = choice
        refresh()
        onChoice(choice)
    }

    private fun refresh() {
        val ringColor = ctx.getColor(KitR.color.kit_texte)
        for ((choice, views) in items) {
            val (cell, ring) = views
            val selected = choice == current
            ring.background = if (selected) GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2f), ringColor)
            } else null
            cell.isSelected = selected
        }
        hexBox.visibility = if (current == LineColor.PERSO) View.VISIBLE else View.GONE
        if (current == LineColor.PERSO) {
            updating = true
            hex.setText(String.format("#%06X", custom and 0xFFFFFF))
            updating = false
        }
    }

    private fun dp(v: Int) = (v * density).toInt()
    private fun dp(v: Float) = (v * density).toInt()
}
