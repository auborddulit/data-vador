package fr.auborddulit.widgetconso

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton

/** Diagnostic : le journal et les dernières réponses des opérateurs (mots de passe et jetons masqués). */
class DiagnosticActivity : KitActivity() {
    private lateinit var p: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_diagnostic)
        p = Prefs(this)
        barreSecondaire(R.string.diagnostic)
        findViewById<NestedScrollView>(R.id.scroll).padForSystemBars()

        findViewById<MaterialButton>(R.id.btn_copier).setOnClickListener {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText(getString(R.string.diag_sujet), p.debugReport()))
            bandeau(getString(R.string.diag_copie))
        }
        findViewById<MaterialButton>(R.id.btn_partager).setOnClickListener {
            val envoi = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.diag_sujet))
                .putExtra(Intent.EXTRA_TEXT, p.debugReport())
            startActivity(Intent.createChooser(envoi, getString(R.string.diag_partager)))
        }
        findViewById<MaterialButton>(R.id.btn_effacer).setOnClickListener {
            confirmer(getString(R.string.diag_effacer_titre), getString(R.string.diag_effacer_texte), getString(R.string.effacer)) {
                p.clearDebug()
                afficher()
            }
        }
        afficher()
    }

    private fun afficher() {
        findViewById<TextView>(R.id.journal).text = p.debugReport()
    }
}
