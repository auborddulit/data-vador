package fr.auborddulit.widgetconso

import android.app.Activity
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import io.github.auborddulit.kit.base.R as KitR

// Petits outils communs aux écrans de l'app, pour suivre le kit graphisme avec des vues Android.

/** Police appliquée à une partie d'un texte (le nom de l'app en Outfit). */
private class PoliceSpan(private val police: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(tp: TextPaint) = appliquer(tp)
    override fun updateMeasureState(tp: TextPaint) = appliquer(tp)
    private fun appliquer(p: Paint) {
        p.typeface = police
    }
}

/** Nom de l'app en Outfit : « Data » fin et gris, « Vador » gras et couleur d'accent. */
fun TextView.nomDeLApp() {
    val fin = ResourcesCompat.getFont(context, KitR.font.kit_outfit_light)
    val gras = ResourcesCompat.getFont(context, KitR.font.kit_outfit_bold)
    val debut = context.getString(R.string.nom_debut)
    val nom = context.getString(R.string.nom_fin)
    val accent = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary)
    val s = SpannableStringBuilder()
    s.append(debut)
    fin?.let { s.setSpan(PoliceSpan(it), 0, debut.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
    s.setSpan(ForegroundColorSpan(context.getColor(KitR.color.kit_texte_secondaire)), 0, debut.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    val d = s.length
    s.append(nom)
    gras?.let { s.setSpan(PoliceSpan(it), d, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
    s.setSpan(ForegroundColorSpan(accent), d, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    text = s
    contentDescription = context.getString(R.string.app_name)
}

/** En-tête d'un écran secondaire : titre et flèche de retour. */
fun Activity.barreSecondaire(@StringRes titre: Int) = barreSecondaire(getString(titre))

fun Activity.barreSecondaire(titre: String) {
    findViewById<MaterialToolbar>(R.id.toolbar).apply {
        title = titre
        setNavigationOnClickListener { finish() }
    }
}

/** Remplit une ligne de réglage (layout ligne_choix) : titre, explication, valeur, chevron si elle ouvre quelque chose. */
fun View.ligne(titre: String, sousTitre: String? = null, valeur: String? = null, onClick: (() -> Unit)? = null) {
    findViewById<TextView>(R.id.titre).text = titre
    findViewById<TextView>(R.id.sous_titre).apply {
        text = sousTitre
        visibility = if (sousTitre.isNullOrEmpty()) View.GONE else View.VISIBLE
    }
    findViewById<TextView>(R.id.valeur).apply {
        text = valeur
        visibility = if (valeur.isNullOrEmpty()) View.GONE else View.VISIBLE
    }
    findViewById<View>(R.id.chevron).visibility = if (onClick != null) View.VISIBLE else View.GONE
    if (onClick != null) {
        isClickable = true
        setOnClickListener { onClick() }
    } else {
        isClickable = false
        setOnClickListener(null)
        background = null
    }
}

/** Liste à choix unique, ouverte depuis une ligne de réglage (4 choix ou plus). */
fun <T> Activity.choixUnique(@StringRes titre: Int, choix: List<Pair<T, String>>, actuel: T, onChoix: (T) -> Unit) {
    val i = choix.indexOfFirst { it.first == actuel }.coerceAtLeast(0)
    MaterialAlertDialogBuilder(this)
        .setTitle(titre)
        .setSingleChoiceItems(choix.map { it.second }.toTypedArray(), i) { d, which ->
            onChoix(choix[which].first)
            d.dismiss()
        }
        .show()
}

/** Question de confirmation pour ce qui ne se défait pas : la question, la conséquence, le verbe. */
fun Activity.confirmer(titre: String, texte: String, verbe: String, onOui: () -> Unit) {
    MaterialAlertDialogBuilder(this)
        .setTitle(titre)
        .setMessage(texte)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(verbe) { _, _ -> onOui() }
        .show()
}

/** Bandeau en bas de l'écran (le guide de style remplace les petits messages par des bandeaux). */
fun Activity.bandeau(texte: String) {
    Snackbar.make(findViewById(R.id.racine), texte, Snackbar.LENGTH_SHORT).show()
}

/** Version installée, pour l'écran À propos et le bas des réglages. */
fun Activity.versionInstallee(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
