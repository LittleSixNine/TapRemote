package com.tapremote.android

import android.app.Activity
import android.app.AlertDialog
import android.os.SystemClock
import android.view.ViewTreeObserver
import android.widget.*

internal fun SleepPlan.countdown()=mediaTime(secondsLeft(SystemClock.elapsedRealtime()).toDouble())

internal fun showSleepTimer(host:Activity,tv:AppleTvEndpoint,updated:()->Unit){
    val sheet=RemoteSheet(host,R.string.sleep_timer)
    with(sheet){
        val prefs=host.options
        var minutes=prefs.getInt("timerMinutes",30).coerceIn(1,180)
        var pause=prefs.getBoolean("timerPause",false)
        val minutesList=listOf(15,30,45,60,90)
        val selected=SleepTimer.current(host)?.takeIf{it.tv.matchesTv(tv)}
        var editing=selected==null
        fun format(m:Int)=host.getString(R.string.minutes_count,m)
        var access=TimerAccess.read(host)
        var checking=selected==null && access.needsGuide && !prefs.getBoolean("timerGuideSeen",false)
        if(selected==null)prefs.edit().putBoolean("timerGuideSeen",true).apply()
        fun finish(ok:Boolean){
            if(!ok)Toast.makeText(host,R.string.timer_failed,Toast.LENGTH_LONG).show()
            dialog.dismiss()
            updated()
        }
        fun start(){
            val due=SystemClock.elapsedRealtime()+minutes*60000L
            val ok=SleepTimer.start(host,tv,due,pause)
            if(ok){
                prefs.edit().putInt("timerMinutes",minutes).putBoolean("timerPause",pause).apply()
            }
            finish(ok)
        }
        var clock:TextView?=null
        fun draw(){
            body.removeAllViews()
            clock=null
            if(checking){
                timerChecks(access){
                    checking=false
                    draw()
                }
                return
            }
            fun checkSettings(){
                action(host.getString(R.string.timer_access)){
                    access=TimerAccess.read(host)
                    checking=true
                    draw()
                }
            }
            put(label(tv.name),0)
            if(!editing && selected!=null){
                clock=label(selected.countdown(),49f,true).apply{setTextColor(amber)}
                put(checkNotNull(clock))
                val time=android.text.format.DateFormat.getTimeFormat(host).format(java.util.Date(
                    System.currentTimeMillis()+selected.due-SystemClock.elapsedRealtime()))
                put(label(time+" · "+host.getString(if(selected.pause)R.string.pause else R.string.device_sleep)))
                if(!selected.exact)put(label(host.getString(
                    if(access.exact)R.string.timer_reschedule else R.string.timer_inexact),13f))
                action(host.getString(R.string.extend_timer),true){finish(SleepTimer.extend(host,selected.id))}
                action(host.getString(R.string.change_timer)){
                    editing=true
                    pause=selected.pause
                    draw()
                }
                action(host.getString(R.string.cancel_timer)){finish(SleepTimer.cancel(host,selected.id))}
                    .setTextColor(0xffff9389.toInt())
                checkSettings()
                return
            }
            val time=android.text.format.DateFormat.getTimeFormat(host)
                .format(java.util.Date(System.currentTimeMillis()+minutes*60000L))
            put(label(format(minutes),36f,true))
            put(label(time+" · "+host.getString(if(pause)R.string.pause else R.string.device_sleep)),0)
            val choices=minutesList.map(::format)+host.getString(R.string.custom)
            repeat(2){row->
                choices(choices.drop(row*3).take(3),
                    (minutesList.indexOf(minutes).takeIf{it>=0}?:5)-row*3){i->
                    val n=i+row*3
                    if(n<5){minutes=minutesList[n];draw()}
                    else{
                        val wheel=NumberPicker(host).apply{minValue=1;maxValue=180;value=minutes;wrapSelectorWheel=false}
                        AlertDialog.Builder(host,android.R.style.Theme_Material_Dialog_Alert)
                            .setTitle(R.string.sleep_timer).setView(wheel)
                            .setPositiveButton(R.string.ok){_,_->wheel.clearFocus();minutes=wheel.value;draw()}
                            .setNegativeButton(R.string.cancel,null).show().styleMediaPanel()
                    }
                }
            }
            choices(listOf(host.getString(R.string.device_sleep),host.getString(R.string.pause)),
                if(pause)1 else 0){pause=it==1;draw()}
            if(!access.exact)put(label(host.getString(R.string.timer_inexact),13f))
            if(access.restricted==true)put(label(host.getString(R.string.timer_background_info),13f))
            action(host.getString(if(selected==null)R.string.start_timer else R.string.change_timer),true){start()}
            checkSettings()
        }
        // A permission prompt and an external settings screen both return
        // focus to the dialog. Re-read the actual state, without polling or
        // interpreting the settings activity's result code as permission.
        val focus=ViewTreeObserver.OnWindowFocusChangeListener{focused->
            if(focused && dialog.isShowing){
                val before=access
                access=TimerAccess.read(host)
                if(before!=access){
                    if(selected!=null && !before.alerts && access.alerts){
                        SleepTimer.current(host)?.takeIf{it.id==selected.id}?.let{SleepTimer.notify(host,it)}
                    }
                    draw()
                }
            }
        }
        val tick=object:Runnable{
            override fun run(){
                if(!dialog.isShowing)return
                if(selected==null)return
                if(SleepTimer.current(host)?.id!=selected.id){
                    dialog.dismiss()
                    updated()
                    return
                }
                clock?.text=selected.countdown()
                body.postDelayed(this,750L)
            }
        }
        draw()
        dialog.setOnDismissListener{
            body.removeCallbacks(tick)
            body.viewTreeObserver.takeIf{it.isAlive}?.removeOnWindowFocusChangeListener(focus)
        }
        show()
        body.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        if(selected!=null)body.post(tick)
    }
}
