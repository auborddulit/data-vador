package fr.auborddulit.widgetconso

import android.app.Application
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Thème choisi dans les réglages (Système · Clair · Sombre)
        Apparence.appliquerTheme(Prefs(this).appTheme)
    }
}

/**
 * Affichage bord à bord (obligatoire depuis Android 15) : on décale le contenu défilant
 * pour qu'il ne passe ni sous la barre de navigation ni sous le clavier.
 */
fun View.padForSystemBars(includeIme: Boolean = true, top: Boolean = false) {
    val start = paddingLeft
    val end = paddingRight
    val bottom = paddingBottom
    val haut = paddingTop
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        var types = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        if (includeIme) types = types or WindowInsetsCompat.Type.ime()
        val b = insets.getInsets(types)
        if (top) v.updatePadding(left = start + b.left, right = end + b.right, top = haut + b.top)
        else v.updatePadding(left = start + b.left, right = end + b.right, bottom = bottom + b.bottom)
        insets
    }
    if (this is ViewGroup) clipToPadding = false
}
