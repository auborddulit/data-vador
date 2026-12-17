package fr.auborddulit.widgetconso

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** Apparence de l'app selon le kit graphisme : thème, couleur d'accent et langue. */
object Apparence {
    fun appliquerTheme(t: AppTheme) {
        AppCompatDelegate.setDefaultNightMode(
            when (t) {
                AppTheme.SYSTEME -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                AppTheme.CLAIR -> AppCompatDelegate.MODE_NIGHT_NO
                AppTheme.SOMBRE -> AppCompatDelegate.MODE_NIGHT_YES
            }
        )
    }

    /** Surcouche de couleur à poser sur le thème d'un écran, avant son affichage. */
    fun surcouche(a: LineColor): Int = when (a) {
        LineColor.SARCELLE -> R.style.Accent_Sarcelle
        LineColor.BLEU -> R.style.Accent_Bleu
        LineColor.PRUNE -> R.style.Accent_Prune
        LineColor.CUIVRE -> R.style.Accent_Cuivre
        LineColor.OCRE -> R.style.Accent_Ocre
        LineColor.VERT -> R.style.Accent_Vert
        LineColor.SYSTEME, LineColor.PERSO -> R.style.Accent_Systeme
    }

    /** Langue de l'app : "" = celle du téléphone, sinon "fr" ou "en". */
    var langue: String
        get() = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(',').substringBefore('-')
        set(v) = AppCompatDelegate.setApplicationLocales(
            if (v.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(v)
        )
}

/** Écran de l'app : prend la couleur d'accent choisie dans les réglages. */
abstract class KitActivity : AppCompatActivity() {
    private var accentApplique: LineColor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val a = Prefs(this).appAccent
        theme.applyStyle(Apparence.surcouche(a), true)
        accentApplique = a
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        // L'accent a changé dans un autre écran : on redessine celui-ci.
        if (accentApplique != null && accentApplique != Prefs(this).appAccent) recreate()
    }
}
