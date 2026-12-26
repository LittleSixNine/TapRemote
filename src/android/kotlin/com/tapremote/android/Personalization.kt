package com.tapremote.android

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import kotlin.math.*

private class DisplaySample(ctx:Context,private val mode:Int,private val cover:Boolean):View(ctx){
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas:Canvas){
        val scale=min(width/80f,height/142f)
        canvas.translate((width-80*scale)/2,0f)
        canvas.scale(scale,scale)
        fun box(x:Float,y:Float,w:Float,h:Float,r:Float,color:Int=0xff39393e.toInt()){
            ink.color=color
            canvas.drawRoundRect(x,y,x+w,y+h,r,r,ink)
        }
        box(1f,1f,78f,140f,14f,Color.BLACK)
        box(8f,10f,10f,10f,5f);box(22f,10f,36f,10f,5f);box(62f,10f,10f,10f,5f)
        if(mode==0){
            box(8f,25f,64f,14f,4f)
            if(cover)box(8f,25f,20f,14f,4f,0xffab835b.toInt())
        }
        if(mode<2){
            val y=if(mode==0)44f else 27f
            box(8f,y,64f,2f,1f);box(8f,y,30f,2f,1f,Color.WHITE)
        }
        val r=22f+mode*3f
        val y=79f-mode*4f
        ink.color=0xff222226.toInt();canvas.drawCircle(40f,y,r,ink)
        ink.color=0xff0c0c0e.toInt();canvas.drawCircle(40f,y,r*.52f,ink)
        canvas.translate(40f,y);ink.color=Color.WHITE;canvas.drawDialMarks(ink,r)
        canvas.translate(-40f,-y)
        box(8f,117f,12f,12f,6f);box(24f,114f,18f,18f,9f)
        box(45f,117f,12f,12f,6f);box(61f,114f,10f,18f,5f)
    }
}

internal class Personalization(private val host:Activity,private val update:()->Unit){
    private val prefs=host.options
    private fun labels(vararg ids:Int)=ids.map{host.getString(it)}
    private fun number(key:String,value:Int){prefs.edit().putInt(key,value).apply();update()}
    private fun toggle(key:String,value:Boolean){prefs.edit().putBoolean(key,value).apply();update()}
    fun display(){
        with(RemoteSheet(host,R.string.main_display)){
            fun draw(){
                body.removeAllViews()
                val mode=prefs.getInt("displayMode",0)
                val cover=prefs.getBoolean("displayCover",true)
                val samples=LinearLayout(host)
                val titles=labels(R.string.show_all,R.string.progress_only,R.string.remote_only)
                for(i in 0..2){
                    val selected=i==mode
                    samples.part(column().apply{
                        background=host.surfaceColor(if(selected)0xff332719.toInt() else 0xff242427.toInt(),17,
                            if(selected)amber else 0xff3b3b40.toInt())
                        setPadding(0,host.px(12),0,host.px(12))
                        addView(DisplaySample(host,i,cover),MATCH_PARENT,host.px(138))
                        addView(label(titles[i],13f,true).apply{
                            minimumHeight=host.px(42)
                            setPadding(host.px(3),host.px(5),host.px(3),0)
                            if(selected)setTextColor(amber)
                        },MATCH_PARENT,WRAP_CONTENT)
                        isSelected=selected
                        setOnClickListener{number("displayMode",i);draw()}
                    })
                }
                put(samples)
                if(mode==0){
                    toggle(R.string.show_cover,cover){toggle("displayCover",it);draw()}
                    if(cover)toggle(R.string.ambient_art,prefs.getBoolean("ambient",true)){toggle("ambient",it)}
                }
                action(host.getString(R.string.setup_done),true){dialog.dismiss()}
            }
            draw();show()
        }
    }
    fun layout(){
        with(RemoteSheet(host,R.string.button_layout)){
            val standard=RemoteOptions.standard
            var order=RemoteOptions.keys(prefs.getString("keyOrder",null)).toMutableList()
            var size=prefs.getInt("keySize",1)
            var selected=-1
            var custom=order!=standard && order!=standard.reversed()
            fun draw(){
                body.removeAllViews()
                choices(labels(R.string.standard,R.string.left_hand,R.string.custom),
                    if(custom)2 else if(order==standard)0 else 1){i->
                    custom=i==2
                    if(!custom)order=(if(i==0)standard else standard.reversed()).toMutableList()
                    selected=-1;draw()
                }
                val preview=LinearLayout(host).apply{background=host.surfaceColor(0xff0e0e10.toInt())}
                val group=Any()
                fun swap(from:Int,to:Int){
                    if(from!=to){
                        java.util.Collections.swap(order,from,to)
                        custom=true
                    }
                    selected=-1
                    draw()
                }
                preview.populateControls(true,true,order,size,{button,slot->
                    val i=order.indexOf(slot)
                    if(i==selected)button.background=host.surfaceColor(0xff422e17.toInt(),if(slot==ControlSlot.VOLUME)28 else 72,amber)
                    button.setOnClickListener{
                        button.pulse(Pulse.LIGHT)
                        if(selected>=0)swap(selected,i) else{selected=i;draw()}
                    }
                    button.enableSorting(i,group,::swap)
                }){_,_,_->}
                preview.minimumHeight=host.px(141)
                put(preview,16)
                put(label(host.getString(R.string.swap_hint),13f))
                caption(R.string.button_size)
                choices(labels(R.string.small_size,R.string.standard,R.string.large_size),size){size=it;draw()}
                action(host.getString(R.string.save),true){
                    prefs.edit().putString("keyOrder",order.joinToString(","){it.name}).putInt("keySize",size).apply()
                    update();dialog.dismiss()
                }
                action(host.getString(R.string.reset_defaults)){
                    order=standard.toMutableList();size=1;selected=-1;custom=false;draw()
                }
            }
            draw();show()
        }
    }
    fun dial(){
        with(RemoteSheet(host,R.string.dial_speed)){
            fun draw(){
                body.removeAllViews()
                val delta=label("+00:00",18f,true).apply{setTextColor(amber)}
                val dial=JogWheel(host,600,1200,true){pos->
                    delta.text=(if(pos<600)"−" else "+")+mediaTime(abs(pos-600).toDouble())
                }
                put(FrameLayout(host).apply{
                    val side=host.px(if(resources.configuration.screenHeightDp<600)166 else 214)
                    addView(dial,FrameLayout.LayoutParams(side,side,Gravity.CENTER))
                })
                put(delta,2)
                caption(R.string.per_turn)
                choices(RemoteOptions.turns.map{host.getString(R.string.seconds,it)},prefs.getInt("dialTurn",1)){
                    number("dialTurn",it);draw()
                }
                caption(R.string.start_angle)
                choices(labels(R.string.steady,R.string.standard,R.string.sensitive),prefs.getInt("dialStart",1)){
                    number("dialStart",it);draw()
                }
                action(host.getString(R.string.setup_done),true){dialog.dismiss()}
                action(host.getString(R.string.reset_defaults)){
                    prefs.edit().remove("dialTurn").remove("dialStart").apply()
                    update();draw()
                }
            }
            draw();show()
        }
    }
    fun haptics(){
        with(RemoteSheet(host,R.string.feedback_force)){
            val steps=labels(R.string.off_level,R.string.light_level,R.string.medium,R.string.strong_level)
            fun draw(){
                body.removeAllViews()
                val enabled=prefs.getBoolean("haptic",true)
                toggle(R.string.haptics,enabled){toggle("haptic",it);draw()}
                if(enabled){
                    fun level(title:Int,key:String,value:Int,sample:Pulse){
                        caption(title)
                        choices(steps,prefs.getInt(key,value)){i->
                            number(key,i)
                            body.pulse(sample)
                            draw()
                        }
                    }
                    level(R.string.button_press,"keyForce",2,Pulse.PRESS)
                    level(R.string.dial_notch,"dialForce",1,Pulse.MARK)
                    toggle(R.string.gentle,prefs.getBoolean("gentle",false)){toggle("gentle",it)}
                    action(host.getString(R.string.test_haptics),true){tryFeedback(host)}
                }
                action(host.getString(R.string.reset_defaults)){
                    prefs.edit().remove("keyForce").remove("dialForce").remove("gentle").remove("haptic").apply()
                    update();draw()
                }
            }
            draw();show()
        }
    }
}
