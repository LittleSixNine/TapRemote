package com.tapremote.android

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.*
import android.widget.LinearLayout
import android.widget.Toast

/** A managed battery is normal. Do not infer a background ban or an OEM
 * auto-start setting from the absence of a Doze exemption. */
internal data class TimerAccess(
    val exact:Boolean,
    val appAlerts:Boolean,
    val blockedChannel:String?,
    val restricted:Boolean?,
    val exempt:Boolean?,
    val manualStartup:Boolean
){
    val alerts get()=appAlerts && blockedChannel==null
    val needsGuide get()=!exact || !alerts || restricted!=false || manualStartup

    companion object {
        fun read(ctx:Context):TimerAccess{
            val manager=ctx.getSystemService(NotificationManager::class.java)
            val enabled=manager.areNotificationsEnabled()
            val blocked=if(!enabled)null else listOf(SleepTimer.CHANNEL,SleepTimer.WARNING).firstOrNull{
                manager.getNotificationChannel(it)?.importance==NotificationManager.IMPORTANCE_NONE
            }
            val restricted=if(Build.VERSION.SDK_INT>=28)runCatching{
                ctx.getSystemService(ActivityManager::class.java).isBackgroundRestricted
            }.getOrNull() else null
            val exempt=runCatching{
                ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
            }.getOrNull()
            val manual=listOf(Build.MANUFACTURER,Build.BRAND).any{
                it.lowercase() in setOf("oppo","oneplus","realme")
            }
            return TimerAccess(SleepTimer.precise(ctx),enabled,blocked,restricted,exempt,manual)
        }
    }
}

private val Activity.appUri get()=Uri.fromParts("package",packageName,null)

// Some system builds omit an individual settings activity. App info is the
// public per-app fallback and also the entry for vendor background controls.
private fun Activity.openTimerSettings(target:Intent?=null){
    val details=Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,appUri)
    for(intent in listOfNotNull(target,details,Intent(Settings.ACTION_SETTINGS))){
        try{
            startActivity(intent)
            return
        }catch(_:ActivityNotFoundException){
            continue
        }catch(_:SecurityException){
            continue
        }
    }
    Toast.makeText(this,R.string.cap_wait,Toast.LENGTH_LONG).show()
}

private fun Activity.notificationSettings(access:TimerAccess){
    if(Build.VERSION.SDK_INT>=33 && !access.appAlerts &&
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED &&
        !options.getBoolean("timerAlertsAsked",false)){
        options.edit().putBoolean("timerAlertsAsked",true).apply()
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),117)
        return
    }
    val id=access.blockedChannel
    val intent=if(id==null)Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        else Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID,id)
    openTimerSettings(intent.putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
}

internal fun RemoteSheet.timerChecks(access:TimerAccess,done:()->Unit){
    fun row(name:Int,hint:Int,status:Int,ready:Boolean,open:()->Unit){
        val entry=LinearLayout(host).apply{
            gravity=Gravity.CENTER_VERTICAL
            background=host.surfaceColor(0xff29292e.toInt(),17)
            setPadding(host.px(14),host.px(12),host.px(12),host.px(12))
            val labels=column()
            labels.addView(label(host.getString(name),16f,true).apply{gravity=Gravity.START})
            labels.addView(label(host.getString(hint),13f).apply{
                gravity=Gravity.START
                setPadding(0,host.px(4),0,0)
            })
            part(labels)
            val tint=if(ready)Color.LTGRAY else amber
            addView(label(host.getString(status),13f,true).apply{
                setTextColor(tint)
                maxWidth=host.px(102)
                setPaddingRelative(host.px(8),0,host.px(4),0)
            },WRAP_CONTENT,WRAP_CONTENT)
            addView(RemoteIcon(host,if(ready)"check" else "right",15f).apply{
                currentColor=tint
            },host.px(18),host.px(24))
            if(!ready)setOnClickListener{pulse(Pulse.LIGHT);open()}
        }
        put(entry,8)
    }
    put(label(host.getString(R.string.timer_access),15f,true),0)
    row(R.string.exact_alarm,if(access.exact)R.string.timer_precision_info else R.string.timer_inexact,
        if(access.exact)R.string.enabled else R.string.timer_allow,access.exact){
        if(Build.VERSION.SDK_INT>=31)host.openTimerSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,host.appUri))
    }
    row(R.string.timer_alerts,R.string.timer_alerts_info,
        if(access.alerts)R.string.enabled else R.string.timer_allow,access.alerts){
        host.notificationSettings(access)
    }
    val state=when(access.restricted){
        true->R.string.timer_restricted
        false->R.string.timer_unrestricted
        null->R.string.timer_manual
    }
    row(R.string.timer_background,R.string.timer_background_info,state,access.restricted==false){
        host.openTimerSettings()
    }
    val power=when(access.exempt){
        true->R.string.timer_exempt
        false->R.string.timer_managed
        null->R.string.timer_manual
    }
    row(R.string.timer_power,R.string.timer_power_info,power,access.exempt==true){
        host.openTimerSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
    if(access.manualStartup)row(R.string.timer_startup,R.string.timer_startup_info,R.string.timer_manual,false){
        host.openTimerSettings()
    }
    action(host.getString(R.string.next_step),true,done)
}
