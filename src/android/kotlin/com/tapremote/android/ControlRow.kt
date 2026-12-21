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
    bind: (RemoteIcon, RemoteKey, String) -> Unit
) {
    layoutDirection=View.LAYOUT_DIRECTION_LTR
    removeAllViews()
    gravity = Gravity.CENTER
    val compact = resources.configuration.screenHeightDp < 510
    val target = if (volume) 380 else 350
    val scale = minOf(1f,(resources.configuration.screenWidthDp-32).coerceAtLeast(1).toFloat()/target,
        if(compact) .64f else 1f)
    fun size(d: Int) = (context.px(d)*scale).roundToInt()
    fun key(kind: String, code: RemoteKey, title: String, iconSize: Float, circle: Boolean=true) =
        RemoteIcon(context,kind,iconSize*scale).apply {
            contentDescription = title
            if (circle) background = context.remoteBezel()
            if (connected) bind(this,code,title)
            isEnabled = connected
        }
    fun space() = addView(View(context), LinearLayout.LayoutParams(0,1,1f))
    val diameter = size(if(volume) 76 else 80)
    if(volume) addView(View(context),size(10),1)
    addView(key("media",RemoteKey.PLAY_PAUSE,context.getString(R.string.play_pause),31f),diameter,diameter)
    space()
    addView(key("back",RemoteKey.MENU,context.getString(R.string.back),41.3f),size(118),size(118))
    space()
    addView(key("tv",RemoteKey.HOME,context.getString(R.string.home),31f),diameter,diameter)
    if(volume) {
        space()
        val rocker = LinearLayout(context).apply {
            orientation=LinearLayout.VERTICAL
            background=context.remoteBezel(27)
            addView(key("high",RemoteKey.VOLUME_UP,context.getString(R.string.volume_up),24f,false),MATCH_PARENT,size(59))
            addView(key("low",RemoteKey.VOLUME_DOWN,context.getString(R.string.volume_down),24f,false),MATCH_PARENT,size(59))
        }
        addView(rocker,size(54),size(118))
        addView(View(context),size(10),1)
    }
}
