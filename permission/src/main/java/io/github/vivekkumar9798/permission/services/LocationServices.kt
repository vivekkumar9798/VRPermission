package io.github.vivekkumar9798.permission.services

import android.app.Activity
import android.app.AlertDialog
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

public object LocationServices {
    @JvmStatic
    public fun isEnabled(context: Context): Boolean {
        val manager = context.getSystemService(LocationManager::class.java) ?: return false
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    @JvmStatic
    public fun isProviderEnabled(context: Context, provider: String): Boolean =
        context.getSystemService(LocationManager::class.java)?.isProviderEnabled(provider) == true

    @JvmStatic
    public fun settingsIntent(): Intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)

    @JvmStatic
    public fun openSettings(context: Context): Boolean = try {
        val intent = settingsIntent()
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (e: RuntimeException) {
        false
    }

    @JvmStatic
    @JvmOverloads
    public fun showEnableDialog(
        activity: Activity,
        title: CharSequence,
        message: CharSequence,
        positiveButton: CharSequence,
        negativeButton: CharSequence? = null,
    ): AlertDialog? {
        if (activity.isFinishing || activity.isDestroyed) return null
        val builder = AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(true)
            .setPositiveButton(positiveButton) { _, _ -> openSettings(activity) }
        negativeButton?.let { builder.setNegativeButton(it, null) }
        val dialog = builder.show()
        (activity as? LifecycleOwner)?.lifecycle?.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                owner.lifecycle.removeObserver(this)
                if (dialog.isShowing) dialog.dismiss()
            }
        })
        return dialog
    }

    @JvmStatic
    public fun observe(context: Context): Flow<Boolean> = callbackFlow {
        val appContext = context.applicationContext
        trySend(isEnabled(appContext))
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                trySend(isEnabled(appContext))
            }
        }
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        awaitClose { appContext.unregisterReceiver(receiver) }
    }.distinctUntilChanged()
}
