package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReceptorAlarma : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Completat in Task 5.
    }

    companion object {
        const val ACTIUNE_DECLANSARE = "com.medplanner.DECLANSARE_ALARMA"
        const val EXTRA_DOZA_ID = "doza_id"
        const val EXTRA_MOMENT = "moment"
    }
}
