package com.tapremote.android

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import kotlin.math.roundToInt

internal fun Context.px(value: Int) = (value * resources.displayMetrics.density).roundToInt()

internal fun Context.remoteBezel(radius: Int = 90): StateListDrawable {
    fun shape(fill: Int) = GradientDrawable().apply {
        cornerRadius = px(radius).toFloat()
        setColor(fill)
        setStroke(px(1), 0xff38383a.toInt())
    }
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), shape(0xff363638.toInt()))
        addState(intArrayOf(), shape(0xff121212.toInt()))
    }
}

internal fun LinearLayout.populateControls(
    connected: Boolean,
    volume: Boolean,
    order:List<ControlSlot> = RemoteOptions.keys(context.options.getString("keyOrder",null)),
    sizeMode:Int=context.options.getInt("keySize",1),
    edit:((View,ControlSlot)->Unit)?=null,
    bind: (RemoteIcon, RemoteKey, String) -> Unit
) {
    layoutDirection=View.LAYOUT_DIRECTION_LTR
    removeAllViews()
    gravity = Gravity.CENTER
    val compact = resources.configuration.screenHeightDp < 510
    val cfg=resources.configuration
    val width=if(edit!=null)minOf(cfg.screenWidthDp-70,430)
        else if(compact && cfg.screenWidthDp>=550)(cfg.screenWidthDp*.54f).toInt()-26 else cfg.screenWidthDp-32
    val target=if(volume)380 else 350
    val factor=when(sizeMode){0->.84f;2->1.09f;else->1f}
    val scale=(minOf(1f,width.coerceAtLeast(1).toFloat()/target,
        if(compact && edit==null) .64f else 1f)*factor)
    if(edit==null && layoutParams!=null){
        val h=context.px(if(compact)76 else 118)
        layoutParams=layoutParams.apply{height=maxOf(h,(context.px(118)*scale).roundToInt()+1)}
    }
    fun size(d: Int) = (context.px(d)*scale).roundToInt()
    fun key(kind: String, code: RemoteKey, title: String, iconSize: Float, circle: Boolean=true) =
        RemoteIcon(context,kind,iconSize*scale).apply {
            contentDescription = title
            if (circle) background = context.remoteBezel()
            if (connected && edit==null) bind(this,code,title)
            isEnabled = connected
        }
    fun space() = addView(View(context), LinearLayout.LayoutParams(0,1,1f))
    val diameter = size(if(volume) 76 else 80)
    val slots=order.filter{volume || it!=ControlSlot.VOLUME}
    for((index,slot) in slots.withIndex()){
        if(index!=0)space()
        val button=when(slot){
            ControlSlot.PLAY->key("media",RemoteKey.PLAY_PAUSE,context.getString(R.string.play_pause),31f)
            ControlSlot.BACK->key("back",RemoteKey.MENU,context.getString(R.string.back),41.3f)
            ControlSlot.HOME->key("tv",RemoteKey.HOME,context.getString(R.string.home),31f)
            ControlSlot.VOLUME->LinearLayout(context).apply {
                orientation=LinearLayout.VERTICAL
                background=context.remoteBezel(27)
                contentDescription=context.getString(R.string.volume)
                addView(key("high",RemoteKey.VOLUME_UP,context.getString(R.string.volume_up),24f,false),MATCH_PARENT,size(59))
                addView(key("low",RemoteKey.VOLUME_DOWN,context.getString(R.string.volume_down),24f,false),MATCH_PARENT,size(59))
            }
        }
        val w=when(slot){ControlSlot.BACK->size(118);ControlSlot.VOLUME->size(54);else->diameter}
        addView(button,w,if(slot==ControlSlot.VOLUME)size(118) else w)
        edit?.invoke(button,slot)
    }
}
