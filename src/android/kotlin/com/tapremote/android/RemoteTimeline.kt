package com.tapremote.android

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun NowPlaying.endText(ctx:Context)=endMillis(System.currentTimeMillis(),System.nanoTime())?.let{
    android.text.format.DateFormat.getTimeFormat(ctx).format(java.util.Date(it))
}

/** Always runs left to right, matching the widget clock and the physical transport keys. */
internal class RemoteTimeline(ctx:Context,private val seek:(NowPlaying,Double)->Unit,
                              open:(()->Unit)?=null):LinearLayout(ctx) {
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
    private var motion:ScrubMotion?=null
    private var offsetY=0f
    private val tick=Runnable { refresh() }
    private var current:NowPlaying?=null
    private var display=0

    init {
        visibility=GONE
        gravity=Gravity.CENTER_VERTICAL
        layoutDirection=LAYOUT_DIRECTION_LTR
        setPadding(ctx.px(6),0,ctx.px(6),0)
        if(open!=null)elapsed.setOnClickListener{open()}
        remaining.setOnClickListener {
            display=if(display==0 && current?.endText(context)==null)2 else (display+1)%3
            refresh()
        }
        addView(elapsed)
        addView(slider,LayoutParams(0,LayoutParams.MATCH_PARENT,1f))
        addView(remaining)
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onStartTrackingTouch(bar:SeekBar){}
            override fun onStopTrackingTouch(bar:SeekBar){}
            override fun onProgressChanged(bar:SeekBar,progress:Int,user:Boolean){
                // Keyboard and accessibility actions do not produce a touch sequence.
                if(!user || !bar.isEnabled || dragging!=null)return
                val item=current?:return
                seek(item,(item.duration?:return)*progress/bar.max)
            }
        })
        slider.setOnTouchListener { v,e->
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    val item=current?:return@setOnTouchListener false
                    val length=item.duration?:return@setOnTouchListener false
                    if(!v.isEnabled)return@setOnTouchListener false
                    removeCallbacks(tick)
                    dragging=item
                    offsetY=e.rawY
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    val width=(v.width-v.paddingLeft-v.paddingRight).coerceAtLeast(1).toFloat()
                    motion=ScrubMotion(length,width,e.x-v.paddingLeft)
                    preview(checkNotNull(motion).target,length)
                }
                MotionEvent.ACTION_MOVE->{
                    val length=dragging?.duration?:return@setOnTouchListener true
                    val dp=abs(e.rawY-offsetY)/resources.displayMetrics.density
                    motion?.let{preview(it.move(e.x-v.paddingLeft,dp),length)}
                }
                MotionEvent.ACTION_UP->{
                    val opened=dragging
                    val value=motion?.target
                    endGesture()
                    if(opened!=null && value!=null && v.isEnabled)seek(opened,value)
                    refresh()
                }
                MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->{endGesture();refresh()}
            }
            true
        }
    }

    fun previewRing(seconds:Int?){
        if(seconds==null){refresh();return}
        val length=current?.duration?:return
        removeCallbacks(tick)
        preview(seconds.toDouble(),length)
    }
    private fun preview(value:Double,length:Double){
        slider.progress=(value/length*slider.max).roundToInt()
        showTime(value,length,true)
    }
    private fun endGesture(){
        if(dragging!=null)slider.parent?.requestDisallowInterceptTouchEvent(false)
        motion=null
        dragging=null
    }
    fun render(item:NowPlaying?,enabled:Boolean){
        dragging?.let{ if(!enabled || item?.sameItem(it)!=true)endGesture() }
        current=item
        slider.isEnabled=enabled
        refresh()
    }
    fun stop(){
        current=null
        endGesture()
        removeCallbacks(tick)
    }

    private fun clock()=TextView(context).apply{
        textSize=12f
        setTextColor(0xffc3c3c9.toInt())
        fontFeatureSettings="tnum"
        setSingleLine()
        minimumHeight=context.px(48)
        minimumWidth=context.px(48)
        gravity=Gravity.CENTER
        setAutoSizeTextTypeUniformWithConfiguration(10,12,1,android.util.TypedValue.COMPLEX_UNIT_SP)
    }

    private fun showTime(position:Double,length:Double,preview:Boolean=false){
        elapsed.text=mediaTime(position)
        val finish=if(display==1 && !preview)current?.endText(context) else null
        remaining.text=when{
            preview->"−"+mediaTime(length-position)
            display==1 && finish!=null->finish
            display==2 || display==1->mediaTime(length)
            else->"−"+mediaTime(length-position)
        }
        remaining.contentDescription=if(finish!=null)
            context.getString(R.string.end_at,finish) else remaining.text
    }

    private fun refresh(){
        removeCallbacks(tick)
        val item=current
        val position=item?.position()
        val length=item?.duration
        if(position==null || length==null){
            endGesture()
            visibility=GONE
            return
        }
        visibility=VISIBLE
        if(dragging!=null)return
        showTime(position,length)
        slider.progress=(position/length*slider.max).roundToInt()
        if(item.playing==true && item.speed>0 && position<length)postDelayed(tick,1000)
    }
}
