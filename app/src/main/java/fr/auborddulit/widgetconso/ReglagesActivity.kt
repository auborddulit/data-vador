package fr.auborddulit.widgetconso

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.materialswitch.MaterialSwitch
import io.github.auborddulit.kit.base.R as KitR

/**
 * Réglages de l'app (maquette docs/maquettes/04-reglages), dans l'ordre du guide de style :
 * Lignes, Alertes, Actualisation, Widget, puis Apparence, Langue, L'appli et la version.
 * Chaque changement s'applique tout de suite.
 */
class ReglagesActivity : KitActivity() {
    private lateinit var p: Prefs
    private lateinit var alertsStatus: TextView

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        afficherEtatAlertes()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reglages)
        p = Prefs(this)
        findViewById<NestedScrollView>(R.id.scroll).padForSystemBars()
        findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        // --- Alertes
        alertsStatus = findViewById(R.id.alerts_status)
        alertsStatus.setOnClickListener { if (!Alerts.canNotify(this)) ouvrirReglagesNotifications() }
        lierAlerte(R.id.alert_thresholds, p.alertThresholds) { p.alertThresholds = it }
        lierAlerte(R.id.alert_pace, p.alertPace) { p.alertPace = it }
        lierAlerte(R.id.alert_login, p.alertLogin) { p.alertLogin = it }

        // --- Widget
        findViewById<View>(R.id.ligne_widget).ligne(getString(R.string.reglage_widget)) {
            startActivity(Intent(this, WidgetConfigActivity::class.java))
        }

        // --- Apparence : thème
        val theme = findViewById<MaterialButtonToggleGroup>(R.id.theme_group)
        theme.check(
            when (p.appTheme) {
                AppTheme.SYSTEME -> R.id.theme_systeme
                AppTheme.CLAIR -> R.id.theme_clair
                AppTheme.SOMBRE -> R.id.theme_sombre
            }
        )
        theme.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val t = when (id) {
                R.id.theme_clair -> AppTheme.CLAIR
                R.id.theme_sombre -> AppTheme.SOMBRE
                else -> AppTheme.SYSTEME
            }
            if (t != p.appTheme) {
                p.appTheme = t
                Apparence.appliquerTheme(t)
            }
        }

        // --- Apparence : couleur d'accent (Système et les 6 accents du kit)
        LineColorPicker(
            findViewById<LinearLayout>(R.id.accent_swatches), null, null, p.appAccent, 0,
            onChoice = { a ->
                if (a != p.appAccent) {
                    p.appAccent = a
                    recreate()
                }
            },
            choices = LineColor.entries.filter { it != LineColor.PERSO },
        )
        findViewById<TextView>(R.id.accent_aide).setText(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) KitR.string.kit_accent_aide_systeme
            else KitR.string.kit_accent_aide_sans_systeme
        )

        // --- Langue
        val langue = findViewById<MaterialButtonToggleGroup>(R.id.langue_group)
        langue.check(
            when (Apparence.langue) {
                "fr" -> R.id.langue_fr
                "en" -> R.id.langue_en
                else -> R.id.langue_systeme
            }
        )
        langue.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val l = when (id) {
                R.id.langue_fr -> "fr"
                R.id.langue_en -> "en"
                else -> ""
            }
            if (l != Apparence.langue) Apparence.langue = l
        }

        // --- L'appli
        findViewById<View>(R.id.ligne_diagnostic).ligne(getString(R.string.diagnostic)) {
            startActivity(Intent(this, DiagnosticActivity::class.java))
        }
        findViewById<View>(R.id.ligne_a_propos).ligne(getString(KitR.string.kit_a_propos)) {
            startActivity(Intent(this, AProposActivity::class.java))
        }
        findViewById<TextView>(R.id.pied).text = getString(R.string.pied_version, versionInstallee())
    }

    override fun onResume() {
        super.onResume()
        // Lignes : le nom et l'état changent après un passage dans les réglages d'une ligne
        val bytelOk = p.bytelAccessToken != null || p.bytelSub.isNotBlank()
        val redOk = p.redLogin.isNotBlank() && p.redPassword != null
        findViewById<View>(R.id.ligne_bytel).ligne(
            getString(R.string.bytel_nom),
            getString(if (bytelOk) R.string.etat_connecte else R.string.etat_non_connecte),
            p.bytelName,
        ) { startActivity(LigneActivity.ouvrir(this, Operator.BYTEL)) }
        findViewById<View>(R.id.ligne_red).ligne(
            getString(R.string.red_nom),
            getString(if (redOk) R.string.etat_connecte else R.string.etat_non_connecte),
            p.redName,
        ) { startActivity(LigneActivity.ouvrir(this, Operator.RED)) }

        // Actualisation : 4 choix, donc une ligne qui ouvre une liste
        val frequences = listOf(
            30 to getString(R.string.rw_actualisation_30), 60 to getString(R.string.rw_actualisation_60),
            180 to getString(R.string.rw_actualisation_180), 360 to getString(R.string.rw_actualisation_360),
        )
        val ligneActu = findViewById<View>(R.id.ligne_actualisation)
        fun afficherActu() {
            ligneActu.ligne(
                getString(R.string.rw_actualisation), null,
                frequences.firstOrNull { it.first == p.refreshMinutes }?.second ?: frequences[1].second,
            ) {
                choixUnique(R.string.rw_actualisation, frequences, p.refreshMinutes) {
                    p.refreshMinutes = it
                    RefreshWorker.schedule(this)
                    afficherActu()
                }
            }
        }
        afficherActu()
        afficherEtatAlertes()
    }

    private fun lierAlerte(id: Int, initial: Boolean, enregistrer: (Boolean) -> Unit) {
        val sw = findViewById<MaterialSwitch>(id)
        sw.isChecked = initial
        sw.setOnCheckedChangeListener { _, on ->
            enregistrer(on)
            if (on) demanderNotifications()
            afficherEtatAlertes()
        }
    }

    private fun alerteActive() = p.alertThresholds || p.alertPace || p.alertLogin

    /** Android 13+ : permission demandée au moment où l'on active une alerte. */
    private fun demanderNotifications() {
        if (Alerts.canNotify(this)) return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun ouvrirReglagesNotifications() {
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    private fun afficherEtatAlertes() {
        alertsStatus.setText(
            when {
                !alerteActive() -> R.string.alertes_aucune
                Alerts.canNotify(this) -> R.string.alertes_ok
                else -> R.string.alertes_bloquees
            }
        )
    }
}
