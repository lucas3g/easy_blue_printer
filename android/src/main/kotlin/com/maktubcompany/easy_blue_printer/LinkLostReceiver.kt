package com.maktubcompany.easy_blue_printer

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.maktubcompany.easy_blue_printer.plugin.di.AppModule

/// Avisa quando a impressora conectada cai: o Android não conta isso ao
/// socket, que segue se dizendo conectado até a próxima escrita falhar.
class LinkLostReceiver(private val onLost: () -> Unit) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val address = when (intent.action) {
            BluetoothDevice.ACTION_ACL_DISCONNECTED ->
                IntentCompat.getParcelableExtra(
                    intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
                )?.address ?: return

            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                if (state != BluetoothAdapter.STATE_TURNING_OFF && state != BluetoothAdapter.STATE_OFF) return
                null
            }

            else -> return
        }
        if (AppModule.handleLinkLostUseCase.execute(address)) onLost()
    }

    fun register(context: Context) {
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        // EXPORTED porque o Bluetooth roda num processo com UID próprio, e não
        // no do sistema: com NOT_EXPORTED o aviso pode não chegar. As duas
        // ações são protegidas, só o sistema consegue enviá-las.
        ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_EXPORTED)
    }
}
