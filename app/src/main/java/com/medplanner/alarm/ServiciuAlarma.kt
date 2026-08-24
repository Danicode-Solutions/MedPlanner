package com.medplanner.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.medplanner.R
import com.medplanner.ui.alarma.ActivitateAlarma
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ServiciuAlarma : Service() {

    @Inject lateinit var pregatire: PregatireAlarma
    @Inject lateinit var setari: SetariAlarme

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var oprireProgramata: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTIUNE_OPRIRE) {
            opreste()
            return START_NOT_STICKY
        }

        val dozaId = intent?.getStringExtra(EXTRA_DOZA_ID) ?: run {
            stopSelf()
            return START_NOT_STICKY
        }

        // Notificarea minimala PRIMA: startForeground trebuie apelat in cateva
        // secunde de la pornire, iar incarcarea din baza e asincrona.
        porneste(notificare(getString(R.string.alarma_titlu_generic), emptyList(), listOf(dozaId)))

        pornesteSunetul()
        programeazaOprirea()

        scope.launch {
            val continut = pregatire.continut(dozaId)
            if (continut == null) {
                opreste()
                return@launch
            }
            actualizeaza(notificare(continut.titlu, continut.randuri.map { it.text }, continut.dozaIds))
            deschideEcranulDeAlarma(continut.dozaIds)
        }

        return START_STICKY
    }

    private fun notificare(titlu: String, randuri: List<String>, dozaIds: List<String>): Notification {
        val ecranPlin = PendingIntent.getActivity(
            this,
            0,
            ActivitateAlarma.intent(this, dozaIds),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, Canale.ALARME)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(titlu)
            .setContentText(randuri.firstOrNull().orEmpty())
            .setStyle(NotificationCompat.InboxStyle().also { stil -> randuri.forEach(stil::addLine) })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(ecranPlin, true)
            .setContentIntent(ecranPlin)
            .apply { actiuni(dozaIds).forEach { addAction(it) } }
            .build()
    }

    /** Butoanele din notificare. Ecranul plin nu apare intotdeauna. */
    private fun actiuni(dozaIds: List<String>): List<NotificationCompat.Action> = listOf(
        actiune(LogicaActiuni.AM_LUAT, getString(R.string.alarma_am_luat), dozaIds, 10),
        actiune("${LogicaActiuni.AMANA}:15", getString(R.string.alarma_amana, 15), dozaIds, 11),
        actiune("${LogicaActiuni.AMANA}:30", getString(R.string.alarma_amana, 30), dozaIds, 12),
    )

    /**
     * Codurile de cerere trebuie sa difere intre actiuni; altfel
     * FLAG_UPDATE_CURRENT suprascrie acelasi PendingIntent si toate butoanele
     * ajung sa faca acelasi lucru — defect care se vede abia pe telefon.
     */
    private fun actiune(
        actiune: String,
        eticheta: String,
        dozaIds: List<String>,
        cod: Int,
    ): NotificationCompat.Action {
        val intent = Intent(this, ReceptorActiuniAlarma::class.java)
            .setAction(actiune)
            .putStringArrayListExtra(LogicaActiuni.EXTRA_DOZA_IDS, ArrayList(dozaIds))
        val pending = PendingIntent.getBroadcast(
            this,
            cod,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(0, eticheta, pending).build()
    }

    private fun porneste(notificare: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_NOTIFICARE, notificare, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_NOTIFICARE, notificare)
        }

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "medplanner:alarma")
            .apply { acquire(setari.durataSunareMinute * 60_000L + 30_000L) }
    }

    private fun actualizeaza(notificare: Notification) {
        getSystemService(NotificationManager::class.java).notify(ID_NOTIFICARE, notificare)
    }

    /**
     * Sunetul merge pe STREAM_ALARM, deci urmeaza volumul de alarma al telefonului,
     * nu volumul media si nu al soneriei. Altfel doza se rateaza pentru ca cineva
     * a dat media pe zero.
     */
    private fun pornesteSunetul() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@ServiciuAlarma, uri)
                isLooping = true
                prepare()
                start()
            }
        }
    }

    private fun programeazaOprirea() {
        oprireProgramata?.cancel()
        oprireProgramata = scope.launch {
            delay(setari.durataSunareMinute * 60_000L)
            opreste()
        }
    }

    private fun deschideEcranulDeAlarma(dozaIds: List<String>) {
        runCatching {
            startActivity(
                ActivitateAlarma.intent(this, dozaIds).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun opreste() {
        oprireProgramata?.cancel()
        player?.runCatching {
            stop()
            release()
        }
        player = null
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        opreste()
        super.onDestroy()
    }

    companion object {
        private const val ID_NOTIFICARE = 1001
        private const val EXTRA_DOZA_ID = "doza_id"
        const val ACTIUNE_OPRIRE = "com.medplanner.OPRESTE_ALARMA"

        fun intentPornire(context: Context, dozaId: String): Intent =
            Intent(context, ServiciuAlarma::class.java).putExtra(EXTRA_DOZA_ID, dozaId)

        fun intentOprire(context: Context): Intent =
            Intent(context, ServiciuAlarma::class.java).setAction(ACTIUNE_OPRIRE)
    }
}
