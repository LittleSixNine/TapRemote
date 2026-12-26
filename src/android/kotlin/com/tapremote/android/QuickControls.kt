package com.tapremote.android

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.widget.*

private val Shortcut.icon get()=when(this){
    Shortcut.TIMER->"timer";Shortcut.NIGHT->"night";Shortcut.LOCK->"lock"
    Shortcut.KEYBOARD->"keyboard";Shortcut.AWAKE->"awake";Shortcut.FEEDBACK->"vibration"
}
private fun Shortcut.title(short:Boolean=false)=when(this){
    Shortcut.TIMER->if(short)R.string.timer_short else R.string.sleep_timer
    Shortcut.NIGHT->if(short)R.string.night_short else R.string.night_mode
    Shortcut.LOCK->R.string.touch_lock
    Shortcut.KEYBOARD->R.string.keyboard
    Shortcut.AWAKE->if(short)R.string.awake_short else R.string.keep_awake
    Shortcut.FEEDBACK->if(short)R.string.vibrate_short else R.string.haptics
}

private fun Context.shortcutRow(
    pins:List<Shortcut>,timer:SleepPlan?=null,press:((Shortcut?)->Unit)?=null,edit:(()->Unit)?=null
)=LinearLayout(this).apply{
    gravity=Gravity.CENTER_VERTICAL
    val pref=context.options
    for(k in pins){
        val selected=when(k){
            Shortcut.NIGHT->pref.getBoolean("night",false)
            Shortcut.AWAKE->pref.getBoolean("awake",false)
            Shortcut.FEEDBACK->pref.getBoolean("haptic",true)
            Shortcut.TIMER->timer!=null
            else->false
        }
        val text=if(k==Shortcut.TIMER && timer!=null)timer.countdown() else context.getString(k.title(true))
        part(context.pill(text,k.icon,selected).apply{
            tag=k
            if(k==Shortcut.TIMER && timer!=null){
                getChildAt(0).visibility=if(resources.configuration.screenWidthDp<375)View.GONE else View.VISIBLE
            }
            if(press!=null)setOnClickListener{press(k)}
            if(edit!=null)setOnLongClickListener{edit();true}
        },context.px(44))
    }
    addView(context.pill("","dots").apply{
        contentDescription=context.getString(R.string.more_quick)
        if(press!=null)setOnClickListener{press(null)}
        if(edit!=null)setOnLongClickListener{edit();true}
    },LinearLayout.LayoutParams(context.px(44),context.px(44)).apply{marginStart=context.px(7)})
}

internal fun editShortcuts(host:Activity,changed:()->Unit){
    val sheet=RemoteSheet(host,R.string.edit_quick)
    val pins=RemoteOptions.pins(host.options.getString("shortcuts",null)).toMutableList()
    with(sheet){
        fun draw(){
            body.removeAllViews()
            put(host.shortcutRow(pins))
            caption(R.string.pinned)
            fun move(from:Int,to:Int){
                if(to !in pins.indices || from !in pins.indices)return
                pins.add(to,pins.removeAt(from))
                draw()
            }
            val group=Any()
            pins.forEachIndexed { i,k->
                val slot=LinearLayout(host).apply{
                    gravity=Gravity.CENTER_VERTICAL
                    background=host.surfaceColor(0xff252529.toInt(),16)
                    fun control(symbol:String,name:Int,click:()->Unit)=RemoteIcon(host,symbol,18f).apply{
                        contentDescription=host.getString(name)+" · "+host.getString(k.title())
                        setOnClickListener{click()}
                    }
                    addView(control("close",R.string.delete){if(pins.size>1){pins.removeAt(i);draw()}}.apply{
                        isEnabled=pins.size>1
                        currentColor=if(isEnabled)0xffff9080.toInt() else Color.GRAY
                    },host.px(42),host.px(49))
                    part(label(host.getString(k.title())).apply{gravity=Gravity.START})
                    if(i>0)addView(control("up",R.string.move_up){move(i,i-1)},host.px(40),host.px(48))
                    if(i<pins.lastIndex)addView(control("down",R.string.move_down){move(i,i+1)},host.px(40),host.px(48))
                    addView(RemoteIcon(host,"grip",20f).apply{currentColor=Color.LTGRAY},host.px(38),host.px(48))
                    enableSorting(i,group,::move)
                }
                put(slot,5)
            }
            put(label(host.getString(R.string.pin_hint),13f))
            caption(R.string.more_quick)
            for(k in Shortcut.entries-pins.toSet())put(host.pill(host.getString(k.title()),k.icon).apply{
                alpha=if(pins.size<3)1f else .55f
                setOnClickListener{
                    if(pins.size<3){pins.add(k);draw()}
                    else Toast.makeText(host,R.string.pin_hint,Toast.LENGTH_SHORT).show()
                }
            },5)
            action(host.getString(R.string.save),true){
                host.options.edit().putString("shortcuts",pins.joinToString(","){it.name}).apply()
                changed()
                dialog.dismiss()
            }
            action(host.getString(R.string.reset_defaults)){pins.clear();pins.addAll(RemoteOptions.defaults);draw()}
        }
        draw()
        show()
    }
}

internal class QuickControls(private val host:Activity,private val tv:AppleTvEndpoint,
    private val refresh:()->Unit,private val settings:()->Unit,private val keyboard:()->Unit,
    private val prepareLock:()->Unit){
    private val prefs=host.options
    val strip=FrameLayout(host)
    private val badge=host.pill("","timer",true)
    private val remaining=host.mediaLabel(13f,true).apply{
        setTextColor(amber)
        setPadding(0,0,host.px(6),0)
    }
    private var locked:Dialog?=null
    val isLocked get()=locked?.isShowing==true
    private var lockTime:TextView?=null
    private var plan:SleepPlan?=null
    private var open=false
    private var more:Dialog?=null
    private val pins get()=RemoteOptions.pins(prefs.getString("shortcuts",null))
    private val ticker=object:Runnable {
        override fun run(){updateTime()}
    }
    init{
        badge.addView(remaining)
        badge.visibility=View.GONE
        badge.setOnClickListener{timer()}
    }
    fun install(parent:FrameLayout){
        parent.addView(badge,FrameLayout.LayoutParams(WRAP_CONTENT,host.px(38),Gravity.START or Gravity.TOP).apply{
            marginStart=host.px(5);topMargin=host.px(6)
        })
    }
    fun onStart(){
        redraw()
        updateTime()
    }
    fun onStop(){badge.removeCallbacks(ticker)}
    fun destroy(){onStop();more?.dismiss();locked?.dismiss()}
    fun setOpen(value:Boolean){open=value;updateTime()}
    private fun timer()=showSleepTimer(host,tv){updateTime()}
    private fun updateTime(){
        badge.removeCallbacks(ticker)
        val before=plan?.id
        plan=SleepTimer.current(host)?.takeIf{it.tv.matchesTv(tv)}
        if(before!=plan?.id)redraw()
        val now=plan
        badge.visibility=if(now!=null && (!open || Shortcut.TIMER !in pins))View.VISIBLE else View.GONE
        lockTime?.text=now?.let{it.countdown()+" · "+host.getString(if(it.pause)R.string.pause else R.string.device_sleep)}.orEmpty()
        if(now!=null){
            val time=now.countdown()
            remaining.text=time
            badge.contentDescription=host.getString(R.string.sleep_timer)+" "+time
            val chip=strip.findViewWithTag<LinearLayout>(Shortcut.TIMER)
            (chip?.getChildAt(1) as? TextView)?.text=time
            chip?.contentDescription=badge.contentDescription
            badge.postDelayed(ticker,500L)
        }
    }
    fun redraw(){
        strip.removeAllViews()
        strip.addView(host.shortcutRow(pins,plan,::run,::edit),MATCH_PARENT,host.px(44))
        badge.visibility=if(plan!=null && (!open || Shortcut.TIMER !in pins))View.VISIBLE else View.GONE
        val night=prefs.getBoolean("night",false)
        host.window.attributes=host.window.attributes.apply{
            screenBrightness=if(night).07f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }
    private fun edit()=editShortcuts(host){redraw()}
    private fun run(k:Shortcut?){
        strip.pulse(Pulse.LIGHT)
        when(k){
            null->more()
            Shortcut.TIMER->timer()
            Shortcut.LOCK->lock()
            Shortcut.KEYBOARD->keyboard()
            else->{
                val key=when(k){Shortcut.NIGHT->"night";Shortcut.AWAKE->"awake";else->"haptic"}
                prefs.edit().putBoolean(key,!prefs.getBoolean(key,key=="haptic")).apply()
                refresh()
            }
        }
    }
    private fun more(){
        val sheet=RemoteSheet(host,R.string.more_quick)
        more=sheet.dialog
        with(sheet){
            fun bind(){
                body.removeAllViews()
                val available=Shortcut.entries.filter{it !in pins}
                for(pair in available.chunked(2)){
                    val row=LinearLayout(host)
                    pair.forEach { k->
                        val selected=when(k){
                            Shortcut.TIMER->plan!=null
                            Shortcut.AWAKE->prefs.getBoolean("awake",false)
                            Shortcut.NIGHT->prefs.getBoolean("night",false)
                            Shortcut.FEEDBACK->prefs.getBoolean("haptic",true)
                            else->false
                        }
                        row.part(host.pill(host.getString(k.title()),k.icon,selected).apply{
                            setOnClickListener{
                                val leave=k==Shortcut.TIMER || k==Shortcut.KEYBOARD || k==Shortcut.LOCK
                                if(leave)dialog.dismiss()
                                run(k)
                                if(!leave)bind()
                            }
                        })
                    }
                    put(row)
                }
                action(host.getString(R.string.edit_quick)){dialog.dismiss();edit()}
                action(host.getString(R.string.settings)){dialog.dismiss();settings()}
            }
            bind()
            show()
        }
    }

    fun lock(){
        if(isLocked)return
        prepareLock()
        val dialog=host.darkPageDialog()
        locked=dialog
        dialog.setCancelable(false)
        dialog.setOnKeyListener{_,code,_->code==KeyEvent.KEYCODE_VOLUME_UP || code==KeyEvent.KEYCODE_VOLUME_DOWN}
        val content=LinearLayout(host).apply{
            gravity=Gravity.CENTER
            orientation=LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            addView(RemoteIcon(host,"lock",26f).apply{currentColor=Color.LTGRAY},host.px(52),host.px(45))
            addView(TextClock(host).apply{gravity=Gravity.CENTER;format12Hour="h:mm";format24Hour="HH:mm";textSize=58f;setTextColor(0xffcbc7c0.toInt())})
            addView(host.mediaLabel(17f).apply{gravity=Gravity.CENTER;text=tv.name+" · "+host.getString(R.string.touch_lock)})
            lockTime=host.mediaLabel(16f).apply{setTextColor(amber);gravity=Gravity.CENTER}
            addView(lockTime,MATCH_PARENT,host.px(50))
            val unlock=RemoteIcon(host,"lock",30f).apply{
                contentDescription=host.getString(R.string.hold_unlock)
                currentColor=amber
                background=host.surfaceColor(0xff30271c.toInt(),41,0xff736249.toInt())
                setOnClickListener{pulse(Pulse.HOLD);dialog.dismiss()}
                val release=Runnable{if(isPressed && hasWindowFocus())performClick()}
                setOnTouchListener{v,e->
                    if(e.actionMasked==MotionEvent.ACTION_DOWN){
                        v.isPressed=true
                        v.postDelayed(release,1000)
                        v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(1000)
                    }else if(e.actionMasked!=MotionEvent.ACTION_MOVE || e.x !in 0f..v.width.toFloat() || e.y !in 0f..v.height.toFloat()){
                        v.removeCallbacks(release)
                        v.isPressed=false
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120)
                    }
                    true
                }
            }
            addView(unlock,LinearLayout.LayoutParams(host.px(80),host.px(80)).apply{topMargin=host.px(if(resources.configuration.screenHeightDp<510)6 else 100)})
            addView(host.mediaLabel(14f).apply{text=host.getString(R.string.hold_unlock);gravity=Gravity.CENTER},MATCH_PARENT,host.px(52))
        }
        dialog.setOnDismissListener{locked=null;lockTime=null}
        dialog.setContentView(ScrollView(host).apply{
            setBackgroundColor(Color.BLACK)
            padForSystemBars()
            isFillViewport=true
            addView(content,MATCH_PARENT,WRAP_CONTENT)
        })
        dialog.window?.apply{attributes=attributes.apply{screenBrightness=.06f}}
        dialog.show()
        updateTime()
    }
}
