package fr.auborddulit.widgetconso

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlin.concurrent.thread

/**
 * Réglages d'une ligne : nom affiché dans le widget, forfait, numéro, puis la connexion.
 * Les champs sont enregistrés en quittant l'écran. La connexion RED se vérifie avec « Enregistrer et tester ».
 */
class LigneActivity : KitActivity() {
    companion object {
        private const val EXTRA_OP = "operateur"
        fun ouvrir(ctx: Context, op: Operator) = Intent(ctx, LigneActivity::class.java).putExtra(EXTRA_OP, op.key)
    }

    private lateinit var p: Prefs
    private lateinit var op: Operator
    private lateinit var nom: TextInputEditText
    private lateinit var forfait: TextInputEditText
    private lateinit var numero: TextInputEditText

    private val connexionBytel = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) {
            bandeau(getString(R.string.bytel_ok))
            thread { Refresher.refreshAll(applicationContext) }
        }
        afficherBytel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ligne)
        p = Prefs(this)
        op = Operator.entries.firstOrNull { it.key == intent.getStringExtra(EXTRA_OP) } ?: Operator.BYTEL
        barreSecondaire(if (op == Operator.BYTEL) R.string.bytel_nom else R.string.red_nom)
        findViewById<NestedScrollView>(R.id.scroll).padForSystemBars()

        nom = findViewById(R.id.nom)
        forfait = findViewById(R.id.forfait)
        numero = findViewById(R.id.numero)
        findViewById<TextInputLayout>(R.id.nom_box).placeholderText = if (op == Operator.BYTEL) "Bouygues" else "RED"
        findViewById<TextInputLayout>(R.id.numero_box).hint =
            getString(if (op == Operator.BYTEL) R.string.ligne_numero_bytel else R.string.ligne_numero_red)

        if (op == Operator.BYTEL) {
            nom.setText(p.bytelName.takeIf { it != "Bouygues" } ?: "")
            forfait.setText(fmtQuota(p.bytelQuotaGo))
            numero.setText(p.bytelLine)
            findViewById<View>(R.id.bloc_bytel).visibility = View.VISIBLE
            findViewById<MaterialButton>(R.id.btn_bytel_connexion).setOnClickListener {
                enregistrer()
                connexionBytel.launch(Intent(this, BytelLoginActivity::class.java))
            }
            findViewById<MaterialButton>(R.id.btn_bytel_deconnexion).setOnClickListener {
                val n = getString(R.string.bytel_nom)
                confirmer(getString(R.string.deconnexion_titre, n), getString(R.string.deconnexion_texte), getString(R.string.se_deconnecter)) {
                    BytelClient.logout(p)
                    p.saveResult(Operator.BYTEL, ConsoResult())
                    ConsoWidgetProvider.updateAll(this)
                    afficherBytel()
                    bandeau(getString(R.string.deconnecte, n))
                }
            }
            afficherBytel()
        } else {
            nom.setText(p.redName.takeIf { it != "RED" } ?: "")
            forfait.setText(fmtQuota(p.redQuotaGo))
            numero.setText(p.redLine)
            findViewById<View>(R.id.bloc_red).visibility = View.VISIBLE
            findViewById<TextInputEditText>(R.id.red_login).setText(p.redLogin)
            majIndiceMotDePasse()
            findViewById<MaterialButton>(R.id.btn_red_tester).setOnClickListener { testerRed() }
        }
    }

    override fun onPause() {
        super.onPause()
        enregistrer()
    }

    private fun afficherBytel() {
        val connecte = p.bytelAccessToken != null || p.bytelSub.isNotBlank()
        findViewById<TextView>(R.id.bytel_etat).setText(if (connecte) R.string.bytel_connecte else R.string.bytel_non_connecte)
        findViewById<MaterialButton>(R.id.btn_bytel_connexion).setText(if (connecte) R.string.se_reconnecter else R.string.se_connecter)
        findViewById<View>(R.id.btn_bytel_deconnexion).visibility = if (connecte) View.VISIBLE else View.GONE
    }

    private fun majIndiceMotDePasse() {
        findViewById<TextInputLayout>(R.id.red_password_box).hint =
            getString(if (p.redPassword != null) R.string.red_mdp_enregistre else R.string.red_mdp)
    }

    private fun testerRed() {
        enregistrer()
        val bouton = findViewById<MaterialButton>(R.id.btn_red_tester)
        val resultat = findViewById<TextView>(R.id.red_resultat)
        bouton.isEnabled = false
        bouton.setText(R.string.test_en_cours)
        thread {
            Refresher.refreshAll(applicationContext)
            val r = p.loadResult(Operator.RED)
            runOnUiThread {
                bouton.isEnabled = true
                bouton.setText(R.string.enregistrer_tester)
                resultat.visibility = View.VISIBLE
                if (r?.error == null && r?.usedGo != null) {
                    resultat.setText(R.string.test_ok)
                    resultat.setTextColor(getColor(io.github.auborddulit.kit.base.R.color.kit_texte_secondaire))
                } else {
                    resultat.text = getString(R.string.test_erreur, r?.error ?: "?")
                    resultat.setTextColor(getColor(io.github.auborddulit.kit.base.R.color.kit_erreur))
                }
            }
        }
    }

    private fun fmtQuota(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()

    private fun lireQuota(def: Double) =
        forfait.text.toString().replace(",", ".").trim().toDoubleOrNull()?.takeIf { it > 0 } ?: def

    private fun enregistrer() {
        if (op == Operator.BYTEL) {
            p.bytelName = nom.text.toString()
            p.bytelQuotaGo = lireQuota(150.0)
            p.bytelLine = numero.text.toString().trim()
        } else {
            p.redName = nom.text.toString()
            p.redQuotaGo = lireQuota(130.0)
            p.redLine = numero.text.toString().trim()
            val login = findViewById<TextInputEditText>(R.id.red_login).text.toString().trim()
            val mdpChamp = findViewById<TextInputEditText>(R.id.red_password)
            val mdp = mdpChamp.text.toString()
            if (login != p.redLogin || mdp.isNotEmpty()) p.redToken = null // identifiants modifiés : nouveau jeton
            p.redLogin = login
            if (mdp.isNotEmpty()) {
                p.redPassword = mdp
                mdpChamp.setText("")
                majIndiceMotDePasse()
            }
        }
        ConsoWidgetProvider.updateAll(this)
    }
}
