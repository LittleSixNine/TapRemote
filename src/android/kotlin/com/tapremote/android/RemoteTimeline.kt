package com.tapremote.android

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

/** Always runs left to right, matching the widget clock and the physical transport keys. */
internal class RemoteTimeline(ctx:Context,private val tv:AppleTvEndpoint):LinearLayout(ctx) {
    private val elapsed=clock()
    private val remaining=clock()
    private val slider=SeekBar(ctx).apply{
        max=10000
        contentDescription=ctx.getString(R.string.seek_position)
        progressTintList=ColorStateList.valueOf(Color.WHITE)
        progressBackgroundTintList=ColorStateList.valueOf(0xff414145.toInt())
        thumbTintList=ColorStateList.valueOf(Color.WHITE)
    }
    private var dragging:NowPlaying?=null
    private var canceled=false
    private val tick=Runnable { refresh() }
    private val observer:()->Unit={refresh()}

    init {
        visibility=GONE
        gravity=Gravity.CENTER_VERTICAL
        layoutDirection=LAYOUT_DIRECTION_LTR
        setPadding(ctx.px(6),0,ctx.px(6),0)
        addView(elapsed)
        addView(slider,LayoutParams(0,LayoutParams.MATCH_PARENT,1f))
        addView(remaining)
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onStartTrackingTouch(bar:SeekBar){
                dragging=WidgetPlayback.current(tv)
                removeCallbacks(tick)
            }
            override fun onProgressChanged(bar:SeekBar,progress:Int,user:Boolean){
                if(!user || canceled)return
                val item=dragging?:WidgetPlayback.current(tv)?:return
                if(!slider.isEnabled)return
        val length=item.duration?:return
                showTime(length*progress/bar.max,length)
                // Keyboard and accessibility actions have no touch start/stop pair.
                if(dragging==null)submit(item)
            }
            override fun onStopTrackingTouch(bar:SeekBar){
                val item=dragging
                dragging=null
                if(!canceled && item!=null)submit(item)
                refresh()
            }
        })
    }

    override fun dispatchTouchEvent(event:MotionEvent):Boolean{
        canceled=event.actionMasked==MotionEvent.ACTION_CANCEL
        val handled=super.dispatchTouchEvent(event)
        canceled=false
        return handled
    }

    fun setControlEnabled(enabled:Boolean){
        if(!enabled)dragging=null
        slider.isEnabled=enabled
    }

    fun observe(enable:Boolean){
        if(!enable){
            dragging=null
            removeCallbacks(tick)
        }
        WidgetPlayback.watchRemote(context.applicationContext,observer,enable)
    }

    private fun submit(item:NowPlaying){
        if(!slider.isEnabled)return
        val length=item.duration?:return
        val app=context.applicationContext
        WidgetPlayback.seek(tv,item,length*slider.progress/slider.max){ok->
            if(!ok)Toast.makeText(app,R.string.seek_failed,Toast.LENGTH_SHORT).show()
        }
    }

    private fun clock()=TextView(context).apply{
        textSize=12f
        setTextColor(0xffc3c3c9.toInt())
        fontFeatureSettings="tnum"
        setSingleLine()
    }

    private fun showTime(position:Double,length:Double){
        elapsed.text=mediaTime(position)
        remaining.text="−"+mediaTime(length-position)
    }

    private fun refresh(){
        removeCallbacks(tick)
        val item=WidgetPlayback.current(tv)
        val position=item?.position()
        val length=item?.duration
        if(position==null || length==null){
            if(dragging!=null){
                canceled=true
                dragging=null
            }
            visibility=GONE
            return
        }
        visibility=VISIBLE
        if(dragging!=null)return
        showTime(position,length)
        slider.progress=(position/length*slider.max).roundToInt()
        if(item.playing==true && position<length)postDelayed(tick,1000)
    }
}
