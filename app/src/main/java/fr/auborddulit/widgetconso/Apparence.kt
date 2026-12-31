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
        LineColor.GRENAT -> R.style.Accent_Grenat
        LineColor.ABRICOT -> R.style.Accent_Abricot
        LineColor.GENET -> R.style.Accent_Genet
        LineColor.SAPIN -> R.style.Accent_Sapin
        LineColor.TORRENT -> R.style.Accent_Torrent
        LineColor.GENTIANE -> R.style.Accent_Gentiane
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
