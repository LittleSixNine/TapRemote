package com.tapremote.android

import android.animation.ValueAnimator
import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.view.*
import android.widget.Toast
import kotlin.math.*
import java.util.concurrent.Executors


// Preserve the phone's preferred touch behavior even if the ring is selected in settings.
internal fun SharedPreferences.selectNavigation(next:Int) {
    val old=getInt("navigation",0)
    val touch=if(next==2)old else next
    edit().apply {
        if(touch in 0..1)putInt("lastTouch",touch)
        putInt("navigation",next)
    }.apply()
}

internal fun SharedPreferences.switchTarget():Int =
    if(getInt("navigation",0)==2)getInt("lastTouch",0).coerceIn(0,1) else 2

internal class RemoteSurface(ctx: Context) : View(ctx) {
    private val feel=PressFeedback(this)
    private val density = resources.displayMetrics.density
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    var expanded=false
        set(value){field=value;invalidate()}
    var small=false
    private val edgeSize get() = if(small) 0f else 48*density
    var step = 32
    private var fade:ValueAnimator?=null
    private var ringFraction=0f
    var mode = 0
        set(value) {
            if(field==value)return
            if(isPressed)release()
            val changeShape=(field==2)!=(value==2)
            field=value
            if(!changeShape)return
            fade?.cancel()
            scheduleFinish()
            val target=if(value==2)1f else 0f
            if(small || !isShown || !isLaidOut){
                ringFraction=target
                invalidate()
                return
            }
            fade=ValueAnimator.ofFloat(ringFraction,target).apply {
                duration=180
                addUpdateListener { ringFraction=it.animatedValue as Float;invalidate() }
                start()
            }
        }
    var tap: (RemoteKey) -> Unit = {}
    var hold: (RemoteKey,Boolean) -> Unit = {_,_->}
    var glide: (Int,Int,Int) -> Unit = {_,_,_->}
    var drawer: () -> Unit = {}
    // Only the phone's main remote attaches a timeline. Watch and setup keep
    // their immediate key-down behaviour.
    var ringPreview:((Int?)->Unit)?=null
    var ringSeek:(NowPlaying,Double)->Unit={_,_->}
    private var gesture:RingGesture?=null
    private var previewing=false
    private val slop=ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
    private var gentle=false
    var ringItem:NowPlaying?=null
        set(value){
            field=value
            gesture?.checkSource(value)
            if(gesture?.state==RingGesture.State.CANCEL)release()
        }
    private var x0=0f
    private var y0=0f
    private var x=0f
    private var y=0f
    private var moved=false
    private var edge=false
    private var held: RemoteKey?=null
    private val radius get() = min(width.toFloat(),height-edgeSize)*(if(small).5f else .38f)
    private val cy get() = (height-edgeSize)*.5f
    private companion object {
        val renderer=Executors.newSingleThreadExecutor()
    }
    private var finish:Bitmap?=null
    private val bounds=RectF()
    private val renderFinish=Runnable {
        val side=diameter()
        if(mode!=2 || side<2 || finish?.width==side || !isAttachedToWindow)return@Runnable
        renderer.execute {
            val pixels=DialFinish.pixels(side,density)
            val bitmap=Bitmap.createBitmap(pixels,side,side,Bitmap.Config.ARGB_8888)
            post {
                if(isAttachedToWindow && mode==2 && diameter()==side){
                    finish=bitmap
                    invalidate()
                }
            }
        }
    }
    private fun diameter()=(radius*2).roundToInt().coerceAtMost(1536)
    private fun scheduleFinish(){
        removeCallbacks(renderFinish)
        // Reuse the previous texture while the app shelf is moving.
        if(mode==2 && isAttachedToWindow && finish?.width!=diameter())
            postDelayed(renderFinish,if(finish==null)0L else 90L)
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        super.onSizeChanged(w,h,oldw,oldh)
        if(gesture!=null)release()
        scheduleFinish()
    }
    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        scheduleFinish()
    }
    override fun onDetachedFromWindow(){
        release()
        removeCallbacks(renderFinish)
        finish=null
        super.onDetachedFromWindow()
    }
    private val longPress = Runnable {
        val ring=gesture
        if(isPressed && isEnabled && ring!=null && ring.beginHold()){
            held=ring.key
            pulse(Pulse.HOLD)
            hold(ring.key,true)
        }else if(!moved && isPressed && !edge && mode!=2) {
            held=RemoteKey.SELECT
            pulse(Pulse.HOLD)
            hold(RemoteKey.SELECT,true)
        }
    }
    init {
        isClickable=true
        isFocusable=true
        contentDescription=ctx.getString(R.string.pad_hint)
        setOnClickListener { pulse(Pulse.PRESS);tap(RemoteKey.SELECT) }
    }
    override fun onDraw(c: Canvas) {
        val r=radius
        if(ringFraction<1f) {
            ink.style=Paint.Style.FILL
            ink.color=if(isPressed) 0xff29292c.toInt() else 0xff1d1d20.toInt()
            ink.alpha=((1f-ringFraction)*255).roundToInt()
            c.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),(if(small) 26 else 42)*density,(if(small) 26 else 42)*density,ink)
            ink.alpha=255
            if(isPressed && !edge && mode!=2 && !small){
                ink.color=0x35ffffff
                c.drawCircle(x.coerceIn(0f,width.toFloat()),y.coerceIn(0f,height.toFloat()),9*density,ink)
            }
        }
        if(r<=1 || ringFraction==0f)return
        val saved=if(ringFraction<1f)c.saveLayerAlpha(0f,0f,width.toFloat(),height.toFloat(),(ringFraction*255).roundToInt()) else c.save()
        c.translate(width*.5f,cy)
        val ring=gesture
        val active=held ?: ring?.takeIf{it.state==RingGesture.State.PRESS}?.key
        if(isPressed && active!=null)c.scale(.978f,.978f)
        val texture=finish
        ink.style=Paint.Style.FILL
        if(texture==null){
            ink.color=0xff101013.toInt()
            c.drawCircle(0f,0f,r,ink)
            ink.color=0xff09090c.toInt()
            c.drawCircle(0f,0f,r*.5f,ink)
        }else{
            // A 1:1 pixel grid keeps the blue noise intact at rest.
            val half=if(abs(texture.width-r*2)<=.5f)texture.width*.5f else r
            val left=(-half+width*.5f).roundToInt()-width*.5f
            val top=(-half+cy).roundToInt()-cy
            bounds.set(left,top,left+half*2,top+half*2)
            ink.isFilterBitmap=abs(texture.width-r*2)>.5f
            c.drawBitmap(texture,null,bounds,ink)
        }
        if(previewing && ring!=null){
            c.drawJog(ink,r,ring.seconds,ring.seconds-ring.start,ring.perTurn)
            c.restoreToCount(saved)
            return
        }
        val angle=when(active){RemoteKey.UP->-135f;RemoteKey.DOWN->45f;RemoteKey.LEFT->135f;RemoteKey.RIGHT->-45f;else->null}
        if(angle!=null){
            ink.color=0xff48494e.toInt()
            ink.style=Paint.Style.STROKE
            ink.strokeCap=Paint.Cap.BUTT
            ink.strokeWidth=r*.5f
            val mid=r*.75f
            c.drawArc(-mid,-mid,mid,mid,angle,90f,false,ink)
        }
        ink.style=Paint.Style.FILL
        if(active==RemoteKey.SELECT){
            ink.color=0xff39393b.toInt()
            c.drawCircle(0f,0f,r*.5f,ink)
        }
        ink.color=0xffdddddd.toInt()
        c.drawDialMarks(ink,r)
        c.restoreToCount(saved)
    }
    private fun direction(dx:Float,dy:Float) = if(abs(dx)>abs(dy)) {
        if(dx>0) RemoteKey.RIGHT else RemoteKey.LEFT
    } else if(dy>0) RemoteKey.DOWN else RemoteKey.UP
    private fun point(phase:Int) = glide(phase,(1000*x/width).toInt().coerceIn(0,1000),(1000*y/height).toInt().coerceIn(0,1000))
    private fun moveRing(ring:RingGesture,e:MotionEvent){
        val before=ring.seconds
        var tick:Pulse?=null
        // Android can batch much of a fast arc into a single MOVE.
        for(i in 0..e.historySize){
            val last=i==e.historySize
            val x=if(last)e.x else e.getHistoricalX(i)
            val y=if(last)e.y else e.getHistoricalY(i)
            val time=if(last)e.eventTime else e.getHistoricalEventTime(i)
            val next=ring.move(x-width*.5f,y-cy,time,gentle)
            if(ring.state==RingGesture.State.CANCEL){release();return}
            if(next!=null && tick!=Pulse.STOP)tick=next
        }
        if(ring.state!=RingGesture.State.PRESS)removeCallbacks(longPress)
        if(ring.state==RingGesture.State.DRIFT)invalidate()
        if(ring.state!=RingGesture.State.TURN)return
        if(ring.source==null){
            release()
            Toast.makeText(context,context.getString(R.string.seek_position)+" · "+
                context.getString(R.string.cap_wait),Toast.LENGTH_SHORT).show()
            return
        }
        if(!previewing && tick==null && !gentle)tick=Pulse.FINE
        pulse(tick)
        if(!previewing || before!=ring.seconds){
            previewing=true
            ringPreview?.invoke(ring.seconds)
            invalidate()
        }
    }
    fun release(cancel:Boolean=true) {
        feel.finish(cancel,false)
        removeCallbacks(longPress)
        gesture=null
        if(previewing){
            previewing=false
            ringPreview?.invoke(null)
        }
        if (isPressed && mode==1 && !edge) point(4)
        held?.let { hold(it,false) }
        held=null; isPressed=false; invalidate()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        if (!isEnabled) return false
        when(e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                x0=e.x; y0=e.y; x=x0; y=y0; moved=false
                edge=y>height-edgeSize
                if(mode==2 && !edge) {
                    val dx=x-width/2f;val dy=y-cy
                    val distance=hypot(dx,dy)
                    if(distance>radius) return false
                    val key=if(distance<=radius*.5f)RemoteKey.SELECT else direction(dx,dy)
                    if(key!=RemoteKey.SELECT && ringPreview!=null){
                        gentle=context.options.gentleDial()
                        gesture=RingGesture(key,dx,dy,radius,slop,e.eventTime,ringItem,context.options.turnSeconds(),context.options.angleThreshold())
                        postDelayed(longPress,ViewConfiguration.getLongPressTimeout().toLong())
                    }else{
                        held=key
                        hold(key,true)
                        feel.start(key==RemoteKey.SELECT,key==RemoteKey.SELECT,false)
                    }
                } else if(!edge) {
                    postDelayed(longPress,450)
                    if(mode==1) point(1)
                }
                if(small) parent?.requestDisallowInterceptTouchEvent(true)
                isPressed=true;invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if(!isPressed)return true
                gesture?.let{moveRing(it,e);return true}
                if(e.x<0 || e.y<0 || e.x>width || e.y>height ||
                    (held!=null && mode==2 && hypot(e.x-width/2,e.y-cy)>radius+8*density)){
                    release()
                    return true
                }
                if(held!=null)return true
                if(edge) {
                    if((if(expanded)e.y-y0 else y0-e.y)>28*density){release();drawer()}
                    return true
                }
                if(mode==1){
                    if(hypot(e.x-x,e.y-y)>3*density) {x=e.x;y=e.y;point(3);invalidate()}
                    if(hypot(e.x-x0,e.y-y0)>9*density) moved=true
                } else if(!moved && hypot(e.x-x,e.y-y)>step*density) {
                    moved=true; tap(direction(e.x-x,e.y-y)); x=e.x;y=e.y
                    pulse(Pulse.LIGHT)
                }
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> release()
            MotionEvent.ACTION_UP -> {
                gesture?.let{ring->
                    moveRing(ring,e)
                    if(gesture!==ring)return true
                    release(false)
                    if(ring.state==RingGesture.State.PRESS){
                        pulse(Pulse.LIGHT)
                        tap(ring.key)
                    }else ring.target?.let{ringSeek(checkNotNull(ring.source),it.toDouble())}
                    return true
                }
                val click=isPressed && !moved && held==null && !edge
                release(false)
                if(click) performClick()
            }
        }
        return true
    }
}
