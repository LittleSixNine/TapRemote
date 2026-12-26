package com.tapremote.android

import kotlin.math.cos
import kotlin.math.sin

private fun testRingGesture(){
    val item=NowPlaying(title="Video",elapsed=120.0,duration=320.0,playing=false,identity=Any())
    fun ring(source:NowPlaying?=item)=RingGesture(RemoteKey.RIGHT,80f,0f,100f,8f,0,source)
    fun RingGesture.arc(degrees:Int,ms:Long=100,r:Double=80.0,gentle:Boolean=false):Pulse? {
        val a=Math.toRadians(degrees.toDouble())
        return move((r*cos(a)).toFloat(),(r*sin(a)).toFloat(),ms,gentle)
    }
    RemoteOptions.turns.forEach { seconds->
        val dial=RingGesture(RemoteKey.RIGHT,80f,0f,100f,8f,0,item,seconds,8.0)
        for(step in 1..24)dial.arc(step*15,step*40L)
        check(dial.target==120+seconds)
    }
    for(threshold in RemoteOptions.thresholds){
        val dial=RingGesture(RemoteKey.RIGHT,80f,0f,100f,4f,0,item,60,threshold)
        dial.arc(7)
        check((dial.target!=null)==(threshold<7))
        dial.arc(10)
        check((dial.target!=null)==(threshold<10))
        dial.arc(16)
        check(dial.target!=null)
    }
    val jitter=ring()
    jitter.arc(-3)
    jitter.arc(4)
    check(jitter.state==RingGesture.State.PRESS && jitter.target==null)
    check(jitter.beginHold() && !jitter.beginHold())
    jitter.arc(90)
    check(jitter.state==RingGesture.State.HOLD && jitter.target==null)
    val drift=ring()
    drift.arc(0,r=64.0)
    check(drift.state==RingGesture.State.DRIFT && !drift.beginHold())
    drift.arc(30)
    check(drift.target==125)
    val inward=ring()
    inward.arc(16,r=48.0)
    check(inward.state==RingGesture.State.DRIFT && inward.target==null)
    inward.arc(18,r=28.0)
    check(inward.state==RingGesture.State.CANCEL && !inward.beginHold())
    val fine=ring()
    check(fine.arc(10,200)==Pulse.FINE && fine.target==122)
    check(fine.arc(30,600)==Pulse.MARK && fine.target==125)
    check(ring().arc(10,200,gentle=true)==null)
    for(sign in listOf(1,-1)){
        val single=ring()
        val a=Math.toRadians(sign*8.5)
        check(single.move((80*cos(a)).toFloat(),(80*sin(a)).toFloat(),200,false)==Pulse.FINE)
        check(single.target==120+sign)
        val pair=ring()
        check(pair.arc(sign*10,200)==Pulse.FINE && pair.target==120+sign*2)
        val turn=ring()
        for(i in 1..120)turn.arc(i*sign*6,i*10L)
        check(turn.target==120+sign*120 && !turn.beginHold())
        turn.checkSource(item.copy(elapsed=121.0))
        check(turn.target!=null)
        for(i in 119 downTo 0)turn.arc(i*sign*6,(240-i)*10L)
        check(turn.state==RingGesture.State.TURN && turn.target==null && !turn.beginHold())
    }
    for(distance in listOf(0.0,39.0,120.0)){
        val cancel=ring()
        cancel.arc(90)
        cancel.arc(90,r=distance)
        cancel.arc(150)
        check(cancel.state==RingGesture.State.CANCEL && cancel.target==null)
    }
    val cross=ring()
    cross.arc(180)
    check(cross.state==RingGesture.State.CANCEL && !cross.beginHold())
    val limit=ring(item.copy(elapsed=319.0))
    check(limit.arc(30)==Pulse.STOP && limit.target==320)
    check(limit.arc(60)==null && limit.target==320)
    check(limit.arc(30,400)==Pulse.MARK && limit.target==315)
    val blocked=ring(null)
    blocked.arc(90)
    check(blocked.state==RingGesture.State.TURN && blocked.target==null && !blocked.beginHold())
    for(other in listOf(null,item.copy(title="Next"),item.copy(identity=Any()))){
        val stale=ring()
        stale.arc(30)
        stale.checkSource(other)
        stale.checkSource(item)
        check(stale.state==RingGesture.State.CANCEL && stale.target==null)
        val pending=ring()
        pending.checkSource(other)
        pending.arc(90)
        check(pending.state==RingGesture.State.TURN && pending.target==null)
    }
}

internal fun testTouchMotion(){
    testRingGesture()
    check(RemoteOptions.pins("NIGHT,INVALID,NIGHT,LOCK,TIMER,KEYBOARD")==listOf(Shortcut.NIGHT,Shortcut.LOCK,Shortcut.TIMER))
    check(RemoteOptions.pins("")==RemoteOptions.defaults)
    check(RemoteOptions.keys("HOME,BACK,BACK,VOLUME")==RemoteOptions.standard)
    check(RemoteOptions.keys("VOLUME,HOME,BACK,PLAY")==RemoteOptions.standard.reversed())
    val tv=AppleTvEndpoint("A","A","127.0.0.1",1234)
    val plan=SleepPlan("abc",tv,12345L,1,false,true)
    check(plan.secondsLeft(12344)==1L && plan.secondsLeft(12346)==0L)
    check(plan.ready("abc",tv,1,12345) && plan.ready("abc",tv,1,72345))
    check(!plan.ready("abc",tv,1,72346) && !plan.ready("abc",tv,1,12344))
    check(!plan.ready("def",tv,1,12346) && !plan.ready("abc",tv,2,12346))
    check(!plan.ready("abc",null,1,12346) && !plan.ready("abc",tv.copy(host="127.0.0.2"),1,12346))
    println("PASS three dial speeds, gesture thresholds, validated shortcuts, control layout and timer guards")
    val press=PressMotion()
    check(press.begin(0,true)==Pulse.PRESS && press.finish(99)==null)
    press.begin(0,true)
    check(press.finish(150)==Pulse.RELEASE && press.longPress()==null)
    press.begin(0,true)
    check(press.finish(200,true)==null && press.longPress()==null)
    press.begin(0,true)
    check(press.longPress()==Pulse.HOLD && press.longPress()==null && press.finish(800)==null)
    check(press.begin(0,false)==Pulse.LIGHT && press.finish(2000)==null)
    for(step in listOf(-1,1))for(gentle in listOf(true,false)){
        val dial=DialMotion(120,300)
        val pulses=(0..60).mapNotNull{dial.move(Math.IEEEremainder(it*step*6.0,360.0),it*100L,gentle)}
        check(dial.seconds==120+step*60)
        check(pulses.count{it==Pulse.MARK}==12 && pulses.count{it==Pulse.FINE}==if(gentle)0 else 48)
        dial.lift()
        check(dial.move(170.0,9999)==null && dial.seconds==120+step*60)
    }
    val fast=DialMotion(10,500)
    val feedback=(0..180).mapNotNull{fast.move(it*6.0,it*10L)}
    check(fast.seconds==190 && feedback.size==12 && feedback.all{it==Pulse.MARK})
    val edge=DialMotion(1,10)
    edge.move(0.0,0)
    check(edge.move(-6.0,100)==Pulse.STOP && edge.move(-12.0,200)==null)
    check(edge.move(-9.0,300)==null && edge.seconds==0)
    check(edge.move(-6.0,400)==Pulse.FINE && edge.move(-12.0,500)==Pulse.STOP)
    check(edge.move(60.0,550)==Pulse.STOP && edge.seconds==10)
}
