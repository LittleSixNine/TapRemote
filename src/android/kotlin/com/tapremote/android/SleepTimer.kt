package com.tapremote.android

import android.app.*
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import java.util.UUID

/** One pending local timer. All PendingIntents carry an immutable generation,
 * never an endpoint, pairing secret, title, or user-entered text. */
internal object SleepTimer {
    private const val FILE="sleep_timer"
    private const val NOTE=416
    internal const val CHANNEL="sleep.v1"
    internal const val WARNING="sleep.warning"
    private fun data(ctx:Context)=ctx.getSharedPreferences(FILE,Context.MODE_PRIVATE)
    private fun boot(ctx:Context)=Settings.Global.getInt(ctx.contentResolver,Settings.Global.BOOT_COUNT,-1)
    private fun alarms(ctx:Context)=ctx.getSystemService(AlarmManager::class.java)
    fun precise(ctx:Context)=Build.VERSION.SDK_INT<31 || alarms(ctx).canScheduleExactAlarms()

    private fun intent(ctx:Context,id:String,op:String)=PendingIntent.getBroadcast(ctx,0,
        Intent(ctx,SleepAlarm::class.java).setData(Uri.fromParts("timer",id,null)).setAction(op),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun read(ctx:Context):SleepPlan? {
        val p=data(ctx)
        val id=p.getString("id",null)?:return null
        val name=p.getString("name",null)?:return null
        val tv=AppleTvEndpoint(name,name,checkNotNull(p.getString("host",null)),p.getInt("port",0))
        return SleepPlan(id,tv,p.getLong("due",0L),p.getInt("boot",-2),
            p.getBoolean("pause",false),p.getBoolean("exact",false))
    }
    @Synchronized fun current(ctx:Context):SleepPlan? {
        val plan=read(ctx)?:return null
        val now=SystemClock.elapsedRealtime()
        val startup=boot(ctx)
        val selected=TelevisionList(ctx).selected()
        if(plan.valid(selected,startup,now) && (!plan.exact || precise(ctx)))return plan
        if(cancel(ctx,plan.id) && plan.boot==startup && plan.tv.matchesTv(selected))
            notify(ctx,plan,failed=true)
        return null
    }
    @Synchronized fun checkDevice(ctx:Context,tv:AppleTvEndpoint){
        read(ctx)?.takeUnless{it.tv.matchesTv(tv)}?.let{cancel(ctx,it.id)}
    }
    @Synchronized fun cancelDevice(ctx:Context,name:String){
        read(ctx)?.takeIf{it.tv.name==name}?.let{cancel(ctx,it.id)}
    }
    private fun unschedule(ctx:Context,id:String){
        for(op in listOf("fire","notice")){
            val call=intent(ctx,id,op)
            alarms(ctx).cancel(call)
            call.cancel()
        }
    }
    @Synchronized fun cancel(ctx:Context,id:String):Boolean {
        if(read(ctx)?.id!=id)return false
        val saved=data(ctx).edit().clear().commit()
        unschedule(ctx,id)
        ctx.getSystemService(NotificationManager::class.java).cancel(NOTE)
        return saved
    }
    @Synchronized fun start(ctx:Context,tv:AppleTvEndpoint,due:Long,pause:Boolean):Boolean {
        if(due<=SystemClock.elapsedRealtime() || !tv.matchesTv(TelevisionList(ctx).selected()))return false
        val old=read(ctx)
        val plan=SleepPlan(UUID.randomUUID().toString(),tv,due,boot(ctx),pause,precise(ctx))
        val manager=alarms(ctx)
        val type=AlarmManager.ELAPSED_REALTIME_WAKEUP
        try{
            val call=intent(ctx,plan.id,"fire")
            if(plan.exact){
                manager.setExactAndAllowWhileIdle(type,due,call)
                // Do not consume the idle wake-up quota for the optional warning.
                if(due>SystemClock.elapsedRealtime()+30000L)
                    manager.setExact(AlarmManager.ELAPSED_REALTIME,due-30000L,intent(ctx,plan.id,"notice"))
            }else manager.setAndAllowWhileIdle(type,due,call)
        }catch(_:RuntimeException){unschedule(ctx,plan.id);return false}
        val saved=data(ctx).edit().putString("id",plan.id).putString("name",tv.name)
            .putString("host",tv.host).putInt("port",tv.port).putInt("boot",plan.boot)
            .putLong("due",due).putBoolean("pause",pause).putBoolean("exact",plan.exact).commit()
        old?.let{unschedule(ctx,it.id)}
        if(!saved){cancel(ctx,plan.id);return false}
        notify(ctx,plan)
        return true
    }
    @Synchronized fun extend(ctx:Context,id:String):Boolean {
        val p=current(ctx)?.takeIf{it.id==id}?:return false
        if(p.due<=SystemClock.elapsedRealtime())return false
        return start(ctx,p.tv,p.due+900_000L,p.pause)
    }
    @Synchronized fun notify(ctx:Context,plan:SleepPlan,warning:Boolean=false,failed:Boolean=false){
        if(if(failed)read(ctx)!=null else read(ctx)?.id!=plan.id)return
        val ui=ctx.uiContext()
        val nm=ctx.getSystemService(NotificationManager::class.java)
        if(!nm.areNotificationsEnabled())return
        val title=ui.getString(R.string.sleep_timer)
        val channel=if(warning)WARNING else CHANNEL
        nm.createNotificationChannel(NotificationChannel(channel,title,
            if(warning)NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW))
        val left=plan.due-SystemClock.elapsedRealtime()
        if(!failed && left<=0)return
        val action=ui.getString(if(plan.pause)R.string.pause else R.string.device_sleep)
        val builder=Notification.Builder(ui,channel).setSmallIcon(R.drawable.ic_tile_remote)
            .setContentTitle(if(warning)ui.getString(R.string.timer_soon) else title)
            .setContentText(if(failed)ui.getString(R.string.timer_failed) else plan.tv.name+" · "+action)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(openRemote(ctx))
            .setOngoing(!failed).setAutoCancel(failed)
        if(!failed){
            builder.setWhen(System.currentTimeMillis()+left).setUsesChronometer(true)
                .setChronometerCountDown(true).setTimeoutAfter(left+60_000L)
            for((op,label) in listOf("extend" to R.string.extend_timer,"cancel" to R.string.cancel))
                builder.addAction(Notification.Action.Builder(null,ui.getString(label),intent(ctx,plan.id,op)).build())
        }else builder.setTimeoutAfter(900_000L)
        runCatching{nm.notify(NOTE,builder.build())}
    }
    @Synchronized private fun claim(ctx:Context,id:String,deadline:Long):Boolean {
        val p=read(ctx)?:return false
        val now=SystemClock.elapsedRealtime()
        return now<=deadline && p.ready(id,TelevisionList(ctx).selected(),boot(ctx),now) && cancel(ctx,id)
    }

    fun execute(ctx:Context,p:SleepPlan,deadline:Long){
        if(current(ctx)?.id!=p.id || SystemClock.elapsedRealtime()<p.due)return
        var claimed=false
        val sent=runCatching{
            if(SystemClock.elapsedRealtime()>deadline)false
            else RemoteRuntime.timed(ctx,p){claim(ctx,p.id,deadline).also{claimed=it}}
        }.getOrDefault(false)
        if(!sent && (claimed || cancel(ctx,p.id)))notify(ctx,p,failed=true)
    }
}

class SleepAlarm:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent){
        val ctx=context.applicationContext
        val token=intent.data?.schemeSpecificPart?:return
        val p=SleepTimer.current(ctx)?.takeIf{it.id==token}?:return
        when(intent.action){
            "cancel"->SleepTimer.cancel(ctx,token)
            "extend"->SleepTimer.extend(ctx,token)
            "notice"->SleepTimer.notify(ctx,p,warning=true)
            "fire"->{
                val result=goAsync()
                val deadline=SystemClock.elapsedRealtime()+8000L
                val wake=ctx.getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"TapRemote:SleepTimer")
                wake.setReferenceCounted(false)
                wake.acquire(9500L)
                val finished=java.util.concurrent.atomic.AtomicBoolean()
                val finish=Runnable{
                    if(finished.compareAndSet(false,true)){
                        if(wake.isHeld)wake.release()
                        result.finish()
                    }
                }
                val handler=Handler(Looper.getMainLooper())
                handler.postDelayed(finish,9100L)
                RemoteRuntime.worker.execute {
                    try{SleepTimer.execute(ctx,p,deadline)}
                    finally{handler.removeCallbacks(finish);finish.run()}
                }
            }
        }
    }
}
