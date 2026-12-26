package com.tapremote.android

import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.content.SharedPreferences
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants as H
import android.view.MotionEvent
import android.view.View
import android.widget.*
import kotlin.math.*

internal fun SharedPreferences.turnSeconds()=RemoteOptions.turns.getOrElse(getInt("dialTurn",1)){60}
internal fun SharedPreferences.angleThreshold()=RemoteOptions.thresholds.getOrElse(getInt("dialStart",1)){8.0}
internal fun SharedPreferences.gentleDial()=getBoolean("gentle",false) || getBoolean("night",false)

// Unlike button clicks, adjacent dial detents must be short enough to remain
// distinct. Cache hardware capabilities, never enqueue a train of late ticks.
private object Detents {
    private var available:Set<Int>?=null
    fun play(ctx:Context,pulse:Pulse,strength:Int):Boolean {
        if(Build.VERSION.SDK_INT<31 || ctx.watch)return false
        val motor=ctx.getSystemService(Vibrator::class.java)?:return false
        val low=VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        val tick=VibrationEffect.Composition.PRIMITIVE_TICK
        val click=VibrationEffect.Composition.PRIMITIVE_CLICK
        val supported=available?:run{
            val ids=intArrayOf(low,tick,click)
            val flags=motor.arePrimitivesSupported(*ids)
            ids.filterIndexed{i,_->flags[i]}.toSet().also{available=it}
        }
        val id=when(pulse){
            Pulse.FINE,Pulse.RELEASE->if(low in supported)low else tick
            Pulse.LIGHT,Pulse.MARK->if(tick in supported)tick else low
            else->click
        }
        if(id !in supported)return false
        val weight=when(pulse){
            Pulse.FINE,Pulse.RELEASE->.38f
            Pulse.LIGHT->.57f
            Pulse.MARK->.82f
            Pulse.PRESS->.78f
            else->1f
        }
        val scale=weight*when(strength){1->.42f;2->.72f;else->1f}
        val effect=VibrationEffect.startComposition().addPrimitive(id,scale).compose()
        if(Build.VERSION.SDK_INT>=33){
            motor.vibrate(effect,android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_TOUCH))
        }else{
            motor.vibrate(effect,android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        }
        return true
    }
}

internal fun View.pulse(effect:Pulse?) {
    if(effect==null || !isHapticFeedbackEnabled || !isEnabled || !isShown)return
    val prefs=context.options
    if(!prefs.getBoolean("haptic",true))return
    val dial=effect==Pulse.FINE || effect==Pulse.MARK || effect==Pulse.STOP
    val strength=prefs.getInt(if(dial)"dialForce" else "keyForce",if(dial)1 else 2)
    if(strength==0)return
    val gentle=prefs.gentleDial()
    if(gentle && (effect==Pulse.FINE || effect==Pulse.RELEASE))return
    val level=if(gentle)1 else strength
    if(runCatching{
        if(android.provider.Settings.System.getInt(context.contentResolver,
            android.provider.Settings.System.HAPTIC_FEEDBACK_ENABLED,1)==0)return
        Detents.play(context,effect,level)
    }.getOrDefault(false))return
    val api=Build.VERSION.SDK_INT
    val kind=when(effect){
        Pulse.PRESS->if(level==1)H.CLOCK_TICK else if(level==3)H.LONG_PRESS else H.VIRTUAL_KEY
        Pulse.LIGHT->if(level==3)H.VIRTUAL_KEY else H.CLOCK_TICK
        Pulse.RELEASE->if(api>=27)H.VIRTUAL_KEY_RELEASE else return
        Pulse.HOLD->H.LONG_PRESS
        Pulse.FINE->if(api>=34 && level<3)H.SEGMENT_FREQUENT_TICK else H.CLOCK_TICK
        Pulse.MARK->if(level==3)H.VIRTUAL_KEY else if(api>=34)H.SEGMENT_TICK else if(level==1)H.CLOCK_TICK else H.VIRTUAL_KEY
        Pulse.STOP->if(level==3)H.LONG_PRESS else H.VIRTUAL_KEY
    }
    performHapticFeedback(kind)
}

internal class PressFeedback(private val view:View) {
    private val motion=PressMotion()
    private val hold=Runnable { if(view.isPressed && view.isEnabled && view.isShown)view.pulse(motion.longPress()) }
    fun start(full:Boolean,long:Boolean=false,animate:Boolean=true) {
        view.removeCallbacks(hold)
        view.pulse(motion.begin(SystemClock.uptimeMillis(),full))
        if(long)view.postDelayed(hold,450)
        if(animate)view.animate().scaleX(.94f).scaleY(.94f).setDuration(65)
    }
    fun finish(cancel:Boolean=false,animate:Boolean=true){
        view.removeCallbacks(hold)
        view.pulse(motion.finish(SystemClock.uptimeMillis(),cancel))
        if(animate)view.animate().scaleX(1f).scaleY(1f).setDuration(105)
    }
}

internal fun Canvas.drawJog(ink:Paint,r:Float,value:Int,offset:Int?=null,perTurn:Int=60){
    ink.strokeCap=Paint.Cap.ROUND
    save()
    for(i in 0 until perTurn){
        val major=i%5==0
        val here=i==value%perTurn
        ink.color=when {here->0xffffbd65.toInt();major->0xffe7e7eb.toInt();else->0xff717178.toInt()}
        ink.strokeWidth=r*(if(here).036f else if(major).019f else .012f)
        drawLine(0f,-r*.91f,0f,-r*(if(major || here).74f else .84f),ink)
        rotate(360f/perTurn)
    }
    restore()
    ink.textAlign=Paint.Align.CENTER
    ink.typeface=Typeface.MONOSPACE
    fun label(text:String,size:Float,y:Float,color:Int){
        ink.color=color
        ink.textSize=r*size
        val available=r*(if(offset==null)1.11f else .86f)
        val width=ink.measureText(text)
        if(width>available)ink.textSize*=available/width
        drawText(text,0f,r*y-(ink.ascent()+ink.descent())*.5f,ink)
    }
    val text=mediaTime(value.toDouble())
    if(offset==null)label(text,.22f,0f,Color.WHITE)
    else{
        label(text,.21f,-.09f,Color.WHITE)
        label((if(offset<0)"−" else "+")+mediaTime(abs(offset).toDouble()),.135f,.135f,0xffffbd65.toInt())
    }
}

internal class JogWheel(ctx:Context,start:Int,limit:Int,private val sampleGesture:Boolean=false,private val update:(Int)->Unit):View(ctx){
    private val dial=DialMotion(start,limit,ctx.options.turnSeconds())
    private var startAngle=0.0
    private var adjusting=false
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private var tracking=false
    val value get()=dial.seconds
    init {
        contentDescription=ctx.getString(R.string.jog)
        isFocusable=true
    }
    override fun onMeasure(w:Int,h:Int) {
        val side=min(MeasureSpec.getSize(w),context.px(264))
        setMeasuredDimension(resolveSize(side,w),resolveSize(side,h))
    }
    override fun onDraw(c:Canvas){
        val r=min(width,height)*.485f
        c.translate(width*.5f,height*.5f)
        ink.color=if(tracking)0xff29292c.toInt() else 0xff202023.toInt()
        c.drawCircle(0f,0f,r,ink)
        ink.color=0xff101012.toInt()
        c.drawCircle(0f,0f,r*.64f,ink)
        c.drawJog(ink,r,value,perTurn=dial.perTurn)
    }
    private fun stop(){
        tracking=false
        dial.lift()
        parent?.requestDisallowInterceptTouchEvent(false)
        invalidate()
    }
    override fun onWindowFocusChanged(hasWindowFocus:Boolean){
        super.onWindowFocusChanged(hasWindowFocus)
        if(!hasWindowFocus && tracking)stop()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        if(!isEnabled)return false
        val x=(e.x-width*.5).toDouble()
        val y=(e.y-height*.5).toDouble()
        val radius=hypot(x,y)/min(width,height).coerceAtLeast(1)
        val angle=Math.toDegrees(atan2(y,x))
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                if(radius !in 0.26..0.51)return false
                parent?.requestDisallowInterceptTouchEvent(true)
                tracking=true
                adjusting=!sampleGesture
                startAngle=angle
                invalidate()
            }
            MotionEvent.ACTION_MOVE->if(!tracking)return true
            else->{stop();return true}
        }
        if(radius<.25){dial.lift();return true}
        if(sampleGesture && !adjusting && e.actionMasked==MotionEvent.ACTION_MOVE){
            if(abs(Math.IEEEremainder(angle-startAngle,360.0))<context.options.angleThreshold())return true
            adjusting=true
        }
        val before=value
        pulse(dial.move(angle,e.eventTime,context.options.gentleDial()))
        if(value!=before){
            update(value)
            invalidate()
        }
        return true
    }
}

internal fun tryFeedback(ctx:Context){
    val box=LinearLayout(ctx).apply{
        orientation=LinearLayout.VERTICAL
        gravity=Gravity.CENTER
        setPadding(ctx.px(16),ctx.px(8),ctx.px(16),ctx.px(8))
        addView(JogWheel(ctx,60,120){})
        val key=TextView(ctx).apply{
            text=ctx.getString(R.string.test_press)
            gravity=Gravity.CENTER
            setTextColor(Color.WHITE)
            minimumHeight=ctx.px(52)
            background=ctx.remoteBezel()
            val feedback=PressFeedback(this)
            setOnTouchListener{ v,e->
                when(e.actionMasked){
                    MotionEvent.ACTION_DOWN->{v.isPressed=true;feedback.start(true,true)}
                    MotionEvent.ACTION_MOVE->if(e.x<0 || e.x>v.width || e.y<0 || e.y>v.height){
                        v.isPressed=false;feedback.finish(true)
                    }
                    else->{v.isPressed=false;feedback.finish(e.actionMasked!=MotionEvent.ACTION_UP)}
                }
                true
            }
            setOnClickListener {pulse(Pulse.PRESS)}
        }
        addView(key,-1,-2)
    }
    AlertDialog.Builder(ctx,android.R.style.Theme_Material_Dialog_Alert)
        .setTitle(R.string.test_haptics).setView(ScrollView(ctx).apply{addView(box)})
        .setPositiveButton(R.string.ok,null).show().styleMediaPanel()
}
