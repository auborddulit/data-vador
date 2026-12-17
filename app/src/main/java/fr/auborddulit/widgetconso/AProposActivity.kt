package fr.auborddulit.widgetconso

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.widget.NestedScrollView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.auborddulit.kit.base.R as KitR

/** À propos, au modèle commun du kit graphisme : version, ce que l'appli envoie, licence, code, auteur, bibliothèques. */
class AProposActivity : KitActivity() {
    private companion object {
        const val DEPOT = "https://github.com/auborddulit/widget-conso-4g"
        const val LICENCE = "https://www.gnu.org/licenses/gpl-3.0.html"

        /** Bibliothèques incluses dans l'app, avec leur licence. */
        val BIBLIOTHEQUES = listOf(
            "AndroidX Core, AppCompat, Activity, WorkManager" to "Apache 2.0",
            "Material Components for Android" to "Apache 2.0",
            "Kotlin, kotlinx.coroutines" to "Apache 2.0",
            "Kit graphisme (auborddulit)" to "MIT",
            "Outfit (police)" to "SIL Open Font License 1.1",
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_a_propos)
        barreSecondaire(KitR.string.kit_a_propos)
        findViewById<NestedScrollView>(R.id.scroll).padForSystemBars()
        findViewById<TextView>(R.id.nom_app).nomDeLApp()

        findViewById<View>(R.id.ligne_version).ligne(getString(KitR.string.kit_version), valeur = versionInstallee())
        findViewById<View>(R.id.ligne_nouveautes).ligne(getString(KitR.string.kit_quoi_de_neuf)) { ouvrir("$DEPOT/releases") }
        findViewById<View>(R.id.ligne_licence).ligne(getString(KitR.string.kit_licence), valeur = "GPL-3.0") { ouvrir(LICENCE) }
        findViewById<View>(R.id.ligne_code).ligne(getString(KitR.string.kit_code_source), valeur = "GitHub") { ouvrir(DEPOT) }
        findViewById<View>(R.id.ligne_auteur).ligne(getString(KitR.string.kit_auteur), valeur = "auborddulit")
        findViewById<View>(R.id.ligne_bibliotheques).ligne(
            getString(KitR.string.kit_bibliotheques), valeur = BIBLIOTHEQUES.size.toString(),
        ) {
            MaterialAlertDialogBuilder(this)
                .setTitle(KitR.string.kit_bibliotheques)
                .setMessage(BIBLIOTHEQUES.joinToString("\n\n") { (nom, licence) -> "$nom\n$licence" })
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun ouvrir(adresse: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)))
        } catch (e: ActivityNotFoundException) {
            bandeau(adresse)
        }
    }
}
