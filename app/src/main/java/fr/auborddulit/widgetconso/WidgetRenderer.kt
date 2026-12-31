package fr.auborddulit.widgetconso

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import io.github.auborddulit.kit.base.R as KitR

/** Construit les RemoteViews du widget selon l'apparence choisie. */
object WidgetRenderer {

    /** Hauteur (dp) à partir de laquelle on affiche la ligne d'info sous chaque barre. */
    private const val EXPANDED_MIN_HEIGHT_DP = 100f

    private data class Palette(
        val bg: Int,
        val text: Int,
        val textSecondary: Int,
        val error: Int,
        val bytel: Int,
        val red: Int,
        val track: Int,
    )

    /** Contexte forcé en thème clair ou sombre, pour lire les couleurs du kit (values / values-night). */
    private fun themed(ctx: Context, night: Boolean): Context {
        val conf = Configuration(ctx.resources.configuration)
        conf.uiMode = (conf.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return ctx.createConfigurationContext(conf)
    }

    /**
     * Couleur d'une ligne. Système = couleur principale du téléphone (Android 12+), sinon Torrent.
     * Perso = la couleur choisie, la même en clair et en sombre.
     */
    fun lineColor(ctx: Context, choice: LineColor, custom: Int, night: Boolean): Int {
        val c = themed(ctx, night)
        return when (choice) {
            LineColor.SYSTEME ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ctx.getColor(if (night) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
                } else c.getColor(KitR.color.kit_torrent)
            LineColor.GRENAT -> c.getColor(KitR.color.kit_grenat)
            LineColor.ABRICOT -> c.getColor(KitR.color.kit_abricot)
            LineColor.GENET -> c.getColor(KitR.color.kit_genet)
            LineColor.SAPIN -> c.getColor(KitR.color.kit_sapin)
            LineColor.TORRENT -> c.getColor(KitR.color.kit_torrent)
            LineColor.GENTIANE -> c.getColor(KitR.color.kit_gentiane)
            LineColor.PERSO -> custom or 0xFF000000.toInt()
        }
    }

    /** Couleurs du kit graphisme : fond de carte, textes, piste des barres, erreur ; et la couleur de chaque ligne. */
    private fun palette(ctx: Context, p: Prefs, night: Boolean): Palette {
        val c = themed(ctx, night)
        return Palette(
            bg = c.getColor(KitR.color.kit_carte),
            text = c.getColor(KitR.color.kit_texte),
            textSecondary = c.getColor(KitR.color.kit_texte_secondaire),
            error = c.getColor(KitR.color.kit_erreur),
            bytel = lineColor(ctx, p.bytelLineColor, p.bytelColor, night),
            red = lineColor(ctx, p.redLineColor, p.redColor, night),
            track = c.getColor(KitR.color.kit_separateur),
        )
    }

    /** Même couleur à 35 % : remplissage "temps écoulé" de la barre. */
    private fun soft(color: Int) = (color and 0x00FFFFFF) or 0x59000000

    fun isNight(ctx: Context) =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun fmt(v: Double): String =
        if (v >= 100) String.format(Locale.FRANCE, "%.0f", v) else String.format(Locale.FRANCE, "%.1f", v)

    private fun time(ms: Long) = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(ms))

    private fun isLoginError(e: String) = ConsoResult(error = e).needsLogin

    fun valueText(used: Double?, total: Double, format: NumberFormat): String {
        if (used == null) return "— Go"
        return when (format) {
            NumberFormat.USED -> "${fmt(used)}/${fmt(total)} Go"
            NumberFormat.REMAINING -> "${fmt((total - used).coerceAtLeast(0.0))} Go restants"
            NumberFormat.PERCENT ->
                if (total > 0) "${String.format(Locale.FRANCE, "%.0f", used / total * 100)} %" else "— %"
        }
    }

    private fun signed(v: Double, decimals: Boolean): String {
        val a = Math.abs(v)
        val n = if (decimals && a < 10) String.format(Locale.FRANCE, "%.1f", a) else String.format(Locale.FRANCE, "%.0f", a)
        return when {
            n.trim('0', ',').isEmpty() -> "0"
            v < 0 -> "−$n" // vrai signe moins
            else -> "+$n"
        }
    }

    /**
     * Deuxième nombre à droite. Renvoie le texte et s'il est négatif (affiché en rouge).
     * La marge suit le format choisi : en Go, ou en % du forfait si les chiffres sont en %.
     */
    fun secondText(
        r: ConsoResult?, total: Double, mode: SecondNumber, format: NumberFormat,
        now: Long = System.currentTimeMillis(),
    ): Pair<String, Boolean>? {
        if (r == null || r.usedGo == null || total <= 0) return null
        return when (mode) {
            SecondNumber.NONE -> null
            SecondNumber.MARGIN -> {
                val m = Forecast.endMarginGo(r, now) ?: return null
                if (format == NumberFormat.PERCENT) "${signed(m / total * 100, false)} %" to (m < 0)
                else signed(m, true) to (m < 0)
            }
            SecondNumber.PER_DAY -> Forecast.perDayGo(r, now)?.let { "${fmt(it)} Go/j" to false }
            SecondNumber.DAYS -> r.daysLeft(now)?.let { "J-$it" to false }
        }
    }

    /** Vue responsive : Android 12+ choisit lui-même la disposition selon la taille. */
    fun forWidget(ctx: Context, mgr: AppWidgetManager, id: Int, refreshing: Boolean): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(
                mapOf(
                    SizeF(180f, 40f) to build(ctx, expanded = false, refreshing = refreshing),
                    SizeF(180f, EXPANDED_MIN_HEIGHT_DP) to build(ctx, expanded = true, refreshing = refreshing),
                )
            )
        }
        val minH = mgr.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        return build(ctx, expanded = minH >= EXPANDED_MIN_HEIGHT_DP, refreshing = refreshing)
    }

    fun build(ctx: Context, expanded: Boolean, refreshing: Boolean): RemoteViews {
        val p = Prefs(ctx)
        val v = RemoteViews(ctx.packageName, if (expanded) R.layout.widget_expanded else R.layout.widget_compact)
        val day = palette(ctx, p, night = false)
        val night = palette(ctx, p, night = true)
        val now = if (isNight(ctx)) night else day

        fun color(viewId: Int, method: String, pick: (Palette) -> Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) v.setColorInt(viewId, method, pick(day), pick(night))
            else v.setInt(viewId, method, pick(now))
        }

        /** Teinte d'une barre secondaire (repère, barre du temps), Android 12+. */
        fun tint(id: Int, method: String, pick: (Palette) -> Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            v.setColorStateList(id, method, ColorStateList.valueOf(pick(day)), ColorStateList.valueOf(pick(night)))
        }

        fun barColors(barId: Int, pick: (Palette) -> Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return // < Android 12 : couleurs du drawable
            v.setColorStateList(
                barId, "setProgressTintList",
                ColorStateList.valueOf(pick(day)), ColorStateList.valueOf(pick(night))
            )
            v.setColorStateList(
                barId, "setSecondaryProgressTintList",
                ColorStateList.valueOf(soft(pick(day))), ColorStateList.valueOf(soft(pick(night)))
            )
            v.setColorStateList(
                barId, "setProgressBackgroundTintList",
                ColorStateList.valueOf(day.track), ColorStateList.valueOf(night.track)
            )
        }

        // Fond : couleur de carte du kit, opaque, à 50 % ou transparent
        color(R.id.bg, "setColorFilter") { it.bg }
        val alpha = when (p.widgetBackground) {
            WidgetBackground.OPAQUE -> 255
            WidgetBackground.SEMI -> 128
            WidgetBackground.TRANSPARENT -> 0
        }
        v.setInt(R.id.bg, "setImageAlpha", alpha)

        val marker = p.timeMarker

        fun fill(
            op: Operator, name: String, nameId: Int, barId: Int, tickId: Int, timeId: Int,
            valueId: Int, extraId: Int, infoId: Int, quota: Double, accent: (Palette) -> Int,
        ) {
            val r = p.loadResult(op)
            val used = r?.usedGo
            val total = r?.totalGo ?: quota
            val err = r?.error

            val progress = if (used != null && total > 0) ((used / total) * 1000).toInt().coerceIn(0, 1000) else 0
            v.setProgressBar(barId, 1000, progress, false)
            // Temps écoulé depuis le début du forfait : repère, barre fine ou teinte claire
            val elapsed = r?.elapsedFraction()
            val elapsedLevel = ((elapsed ?: 0.0) * 1000).toInt().coerceIn(0, 1000)
            v.setInt(barId, "setSecondaryProgress", if (marker == TimeMarker.TINT) elapsedLevel else 0)
            val showTick = marker == TimeMarker.TICK && elapsed != null
            v.setViewVisibility(tickId, if (showTick) View.VISIBLE else View.INVISIBLE)
            v.setProgressBar(tickId, 1000, elapsedLevel.coerceAtLeast(1), false)
            tint(tickId, "setProgressTintList") { it.text }
            val showTime = marker == TimeMarker.BAR && elapsed != null
            v.setViewVisibility(timeId, if (showTime) View.VISIBLE else View.GONE)
            v.setProgressBar(timeId, 1000, elapsedLevel, false)
            tint(timeId, "setProgressTintList") { it.textSecondary }
            tint(timeId, "setProgressBackgroundTintList") { it.track }
            v.setTextViewText(nameId, name)
            val days = r?.daysLeft()

            var value = when {
                err != null && isLoginError(err) && used == null -> ctx.getString(R.string.w_a_connecter)
                err != null && isLoginError(err) -> ctx.getString(R.string.w_a_reconnecter)
                else -> valueText(used, total, p.widgetFormat)
            }
            if (refreshing) value = "⟳ $value"
            else if (err != null && !isLoginError(err)) value = "⚠ $value"
            v.setTextViewText(valueId, value)
            color(valueId, "setTextColor") { if (err != null) it.error else it.text }
            color(nameId, "setTextColor") { it.text }
            barColors(barId, accent)

            // Deuxième nombre : couleur d'accent, rouge seulement si la marge est négative
            val second = if (err != null && isLoginError(err)) null
            else secondText(r, total, p.secondNumber, p.widgetFormat)
            if (second == null) {
                v.setViewVisibility(extraId, View.GONE)
            } else {
                v.setViewVisibility(extraId, View.VISIBLE)
                v.setTextViewText(extraId, second.first)
                color(extraId, "setTextColor") { if (second.second) it.error else accent(it) }
            }

            v.setContentDescription(
                barId,
                "$name : " + (if (used != null) "${fmt(used)} gigaoctets utilisés sur ${fmt(total)}" else "pas de données") +
                    (if (days != null && elapsed != null) ", ${(elapsed * 100).toInt()} % du mois écoulé, renouvellement dans $days jours" else "") +
                    (r?.let { Forecast.endMarginGo(it) }?.let { m ->
                        if (m >= 0) ", il resterait environ ${fmt(m)} gigaoctets au renouvellement"
                        else ", dépassement estimé de ${fmt(-m)} gigaoctets"
                    } ?: "") +
                    (err?.let { ". $it" } ?: "")
            )

            if (expanded) {
                val info = when {
                    err != null -> err
                    r != null && r.updatedAt > 0 -> buildString {
                        r.resetDate?.let { append(ctx.getString(R.string.w_renouv, it)) }
                        if (days != null) append(" (J-$days)")
                        if (r.resetDate != null || days != null) append(" · ")
                        append(ctx.getString(R.string.w_maj, time(r.updatedAt)))
                    }
                    else -> ctx.getString(R.string.w_ouvrir_app)
                }
                v.setTextViewText(infoId, info)
                color(infoId, "setTextColor") { if (err != null) it.error else it.textSecondary }
            }
        }

        fill(
            Operator.BYTEL, p.bytelName, R.id.bytel_name, R.id.bytel_bar, R.id.bytel_tick, R.id.bytel_time,
            R.id.bytel_value, R.id.bytel_extra, R.id.bytel_info, p.bytelQuotaGo,
        ) { it.bytel }
        fill(
            Operator.RED, p.redName, R.id.red_name, R.id.red_bar, R.id.red_tick, R.id.red_time,
            R.id.red_value, R.id.red_extra, R.id.red_info, p.redQuotaGo,
        ) { it.red }

        // Toucher le widget : actualiser. Toucher un nom d'opérateur : ouvrir l'app.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val refresh = Intent(ctx, ConsoWidgetProvider::class.java).setAction(ConsoWidgetProvider.ACTION_REFRESH)
        val refreshPi = PendingIntent.getBroadcast(ctx, 0, refresh, flags)
        v.setOnClickPendingIntent(R.id.content, refreshPi)
        val openPi = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), flags)
        v.setOnClickPendingIntent(R.id.bytel_name, openPi)
        v.setOnClickPendingIntent(R.id.red_name, openPi)
        return v
    }
}
