package fr.auborddulit.widgetconso

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.View
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import io.github.auborddulit.kit.base.R as KitR

/**
 * Accueil (maquette docs/maquettes/03-accueil) : l'icône et le nom à gauche, ⟳ et ⚙ à droite,
 * puis une carte par ligne. Tout ce qui se règle est derrière la ⚙.
 */
class MainActivity : KitActivity() {
    private lateinit var p: Prefs
    private lateinit var carteBytel: View
    private lateinit var carteRed: View
    private lateinit var maj: TextView
    private lateinit var actualiser: ImageButton
    private var enCours = false

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        p = Prefs(this)

        findViewById<View>(R.id.entete).padForSystemBars(includeIme = false, top = true)
        findViewById<NestedScrollView>(R.id.scroll).padForSystemBars()
        findViewById<TextView>(R.id.nom_app).nomDeLApp()
        carteBytel = findViewById(R.id.carte_bytel)
        carteRed = findViewById(R.id.carte_red)
        maj = findViewById(R.id.maj)
        actualiser = findViewById(R.id.btn_actualiser)

        actualiser.setOnClickListener { actualiserTout() }
        findViewById<ImageButton>(R.id.btn_reglages).setOnClickListener {
            startActivity(Intent(this, ReglagesActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btn_pin).setOnClickListener { pinWidget() }

        // Première ouverture avec une alerte active : on demande la permission de notifier (Android 13+)
        if (!p.notifAsked && (p.alertThresholds || p.alertPace || p.alertLogin)) {
            p.notifAsked = true
            if (Build.VERSION.SDK_INT >= 33 && !Alerts.canNotify(this)) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        RefreshWorker.schedule(this)
    }

    override fun onResume() {
        super.onResume()
        afficher()
        // Encadré « Ajouter le widget » seulement si le lanceur le permet et qu'aucun widget n'est posé
        val mgr = getSystemService(AppWidgetManager::class.java)
        findViewById<View>(R.id.encadre_widget).visibility =
            if (mgr?.isRequestPinAppWidgetSupported == true && !ConsoWidgetProvider.hasWidgets(this)) View.VISIBLE
            else View.GONE
    }

    private fun actualiserTout() {
        if (enCours) return
        enCours = true
        actualiser.isEnabled = false
        maj.setText(R.string.actualisation_en_cours)
        thread {
            Refresher.refreshAll(applicationContext)
            runOnUiThread {
                enCours = false
                actualiser.isEnabled = true
                afficher()
            }
        }
    }

    private fun afficher() {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        remplir(
            carteBytel, Operator.BYTEL, getString(R.string.bytel_nom),
            connecte = p.bytelAccessToken != null || p.bytelSub.isNotBlank(), numero = p.bytelLine, quota = p.bytelQuotaGo,
            couleur = WidgetRenderer.lineColor(this, p.bytelLineColor, p.bytelColor, night),
        )
        remplir(
            carteRed, Operator.RED, getString(R.string.red_nom),
            connecte = p.redLogin.isNotBlank() && p.redPassword != null, numero = p.redLine, quota = p.redQuotaGo,
            couleur = WidgetRenderer.lineColor(this, p.redLineColor, p.redColor, night),
        )
        if (!enCours) {
            val dernier = Operator.entries.mapNotNull { p.loadResult(it)?.updatedAt }.filter { it > 0 }.maxOrNull()
            maj.text = when {
                dernier == null -> ""
                DateUtils.isToday(dernier) -> getString(R.string.maj_aujourdhui, heure(dernier))
                else -> getString(R.string.maj_date, DateFormat.getDateInstance(DateFormat.SHORT).format(Date(dernier)), heure(dernier))
            }
        }
    }

    private fun heure(ms: Long) = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))

    private fun remplir(
        carte: View, op: Operator, nom: String, connecte: Boolean, numero: String, quota: Double, couleur: Int,
    ) {
        val r = p.loadResult(op)
        carte.findViewById<TextView>(R.id.nom).text = nom
        val etat = getString(if (connecte) R.string.etat_connecte else R.string.etat_non_connecte)
        carte.findViewById<TextView>(R.id.etat).text =
            if (numero.isNotBlank()) getString(R.string.etat_ligne, etat, numero) else etat

        val used = r?.usedGo
        val total = r?.totalGo ?: quota
        val valeur = carte.findViewById<TextView>(R.id.valeur)
        val sur = carte.findViewById<TextView>(R.id.total)
        val barre = carte.findViewById<ProgressBar>(R.id.barre)
        barre.progressTintList = ColorStateList.valueOf(couleur)
        if (used != null) {
            valeur.text = getString(R.string.carte_valeur, go(used))
            sur.text = getString(R.string.carte_sur, go(total))
            barre.progress = if (total > 0) ((used / total) * 1000).toInt().coerceIn(0, 1000) else 0
            barre.contentDescription = "$nom : ${valeur.text} ${sur.text}"
        } else {
            valeur.text = "—"
            sur.setText(R.string.carte_pas_de_donnees)
            barre.progress = 0
            barre.contentDescription = sur.text
        }

        // Repère du jour : la part du mois écoulée
        val repere = carte.findViewById<View>(R.id.repere)
        val ecoule = r?.elapsedFraction()
        if (ecoule != null && used != null) {
            repere.visibility = View.VISIBLE
            val cadre = carte.findViewById<View>(R.id.barre_cadre)
            cadre.post {
                val x = (cadre.width * ecoule).toFloat() - repere.width / 2f
                repere.translationX = if (cadre.layoutDirection == View.LAYOUT_DIRECTION_RTL) -x else x
            }
        } else {
            repere.visibility = View.GONE
        }

        // Marge prévue au renouvellement, en rouge d'erreur si elle est négative
        val ligneMarge = carte.findViewById<View>(R.id.marge_ligne)
        val m = r?.let { Forecast.endMarginGo(it) }
        if (m != null) {
            ligneMarge.visibility = View.VISIBLE
            carte.findViewById<TextView>(R.id.marge).apply {
                text = getString(R.string.carte_valeur, (if (m >= 0) "+" else "−") + go(Math.abs(m)))
                setTextColor(if (m < 0) getColor(KitR.color.kit_erreur) else couleur)
            }
        } else {
            ligneMarge.visibility = View.GONE
        }

        val renouv = carte.findViewById<TextView>(R.id.renouvellement)
        val jours = r?.daysLeft()
        renouv.text = when {
            r?.resetDate != null && jours != null -> getString(R.string.carte_renouvellement, r.resetDate, jours)
            r?.resetDate != null -> getString(R.string.carte_renouvellement_simple, r.resetDate)
            else -> ""
        }
        renouv.visibility = if (renouv.text.isNullOrEmpty()) View.GONE else View.VISIBLE

        // Erreur ou connexion à faire : le message, et un bouton vers les réglages de la ligne
        val erreur = carte.findViewById<TextView>(R.id.erreur)
        erreur.text = r?.error
        erreur.visibility = if (r?.error != null) View.VISIBLE else View.GONE
        val aConnecter = !connecte || r?.needsLogin == true
        carte.findViewById<MaterialButton>(R.id.connecter).apply {
            visibility = if (aConnecter) View.VISIBLE else View.GONE
            setOnClickListener { startActivity(LigneActivity.ouvrir(this@MainActivity, op)) }
        }
    }

    private fun go(v: Double): String =
        if (v >= 100 || v % 1.0 == 0.0) String.format(Locale.getDefault(), "%.0f", v)
        else String.format(Locale.getDefault(), "%.1f", v)

    /** Ajout du widget en un geste (Android 8+), recommandé par Android. */
    private fun pinWidget() {
        val mgr = getSystemService(AppWidgetManager::class.java) ?: return
        val ok = mgr.requestPinAppWidget(ComponentName(this, ConsoWidgetProvider::class.java), null, null)
        if (!ok) bandeau(getString(R.string.widget_ajout_impossible))
    }
}
