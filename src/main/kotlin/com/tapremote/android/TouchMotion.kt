package com.tapremote.android

import kotlin.math.*

internal enum class Pulse { PRESS, LIGHT, RELEASE, HOLD, FINE, MARK, STOP }

internal class PressMotion {
    private var down:Long?=null
    private var strong=false
    private var held=false

    fun begin(now:Long,full:Boolean):Pulse {
        down=now
        strong=full
        held=false
        return if(full)Pulse.PRESS else Pulse.LIGHT
    }
    fun longPress():Pulse? {
        if(down==null || held)return null
        held=true
        return Pulse.HOLD
    }
    fun finish(now:Long,cancel:Boolean=false):Pulse? {
        val start=down?:return null
        down=null
        return if(!cancel && strong && !held && now-start>=100)Pulse.RELEASE else null
    }
}

// One contact owns either a navigation key or a seek. Neither path can switch
// to the other after it has produced an action, even if the finger reverses.
internal class RingGesture(
    val key:RemoteKey, private val x0:Float, private val y0:Float,
    private val radius:Float, private val slop:Float, now:Long, item:NowPlaying?,
    val perTurn:Int=60,private val engageDegrees:Double=8.0
) {
    enum class State { PRESS, DRIFT, HOLD, TURN, CANCEL }
    var state=State.PRESS
        private set
    private val startAngle=angle(x0,y0)
    private val startRadius=hypot(x0,y0)
    private var lastAngle=startAngle
    var source=item
        private set
    val start=item?.position()?.toInt() ?: 0
    private val dial=item?.duration?.let{DialMotion(start,it.toInt(),perTurn).apply{move(startAngle,now)}}
    val seconds get()=dial?.seconds ?: start
    val target get()=seconds.takeIf{state==State.TURN && source!=null && it!=start}
    private fun angle(x:Float,y:Float)=Math.toDegrees(atan2(y.toDouble(),x.toDouble()))

    fun checkSource(current:NowPlaying?){
        val original=source ?: return
        if(current?.sameItem(original)==true)return
        source=null
        if(state==State.TURN)state=State.CANCEL
    }

    fun beginHold():Boolean {
        if(state!=State.PRESS)return false
        state=State.HOLD
        return true
    }

    fun move(x:Float,y:Float,now:Long,gentle:Boolean):Pulse? {
        if(state==State.CANCEL)return null
        val distance=hypot(x,y)
        if(distance<radius*.42f || distance>radius*1.16f){
            state=State.CANCEL
            return null
        }
        if(state==State.HOLD)return null
        val angle=angle(x,y)
        // A jump across the centre can otherwise look like half a revolution.
        if(abs(Math.IEEEremainder(angle-lastAngle,360.0))>110){
            state=State.CANCEL
            return null
        }
        lastAngle=angle
        if(state!=State.TURN){
            if(hypot(x-x0,y-y0)<=slop)return null
            state=State.DRIFT
            val turn=abs(Math.IEEEremainder(angle-startAngle,360.0))
            // Sliding straight in to cancel can also change the angle slightly.
            // Require more travel around the ring than across it to engage.
            val arc=Math.toRadians(turn)*min(startRadius,distance)
            if(turn<engageDegrees || arc<slop || arc<abs(distance-startRadius))return null
            state=State.TURN
        }
        if(source==null)return null
        return dial?.move(angle,now,gentle)
    }
}

// The shaft follows the finger, independent of the pulse rate and phone motor.
internal class DialMotion(start:Int,val limit:Int,val perTurn:Int=60) {
    var seconds=start.coerceIn(0,limit)
        private set
    private var exact=seconds.toDouble()
    private var lastAngle:Double?=null
    private var lastTime=0L
    private var lastTick:Long?=null
    private var speed=0.0

    fun lift(){
        lastAngle=null
        speed=0.0
        exact=seconds.toDouble()
    }

    fun move(angle:Double,now:Long,gentle:Boolean=false):Pulse? {
        val before=lastAngle
        val dt=(now-lastTime).coerceAtLeast(1)
        lastTime=now
        lastAngle=angle
        if(before==null)return null
        val delta=Math.IEEEremainder(angle-before,360.0)*perTurn/360.0
        exact=(exact+delta).coerceIn(0.0,limit.toDouble())
        val old=seconds
        if(abs(exact-old)>=.6)seconds=exact.roundToInt()
        val sample=abs(delta)*1000/dt
        speed=if(dt>160 || speed==0.0)sample else speed*.65+sample*.35
        if(seconds==old)return null
        val stop=seconds==0 || seconds==limit
        if(!stop && lastTick?.let{now-it<55}==true)return null
        fun crosses(step:Int)=if(seconds>old)seconds/step!=old/step
            else (seconds-1)/step!=(old-1)/step
        val tick=when {
            stop->Pulse.STOP
            speed>40 && !crosses(15)->null
            crosses(5)->Pulse.MARK
            gentle || speed>12->null
            else->Pulse.FINE
        }
        if(tick!=null)lastTick=now
        return tick
    }
}
