package com.tapremote.android

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.os.SystemClock
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import kotlin.math.abs

internal fun AlertDialog.styleMediaPanel(){
    val ctx=context
    window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply{
        setColor(0xff1d1d20.toInt())
        cornerRadius=ctx.px(26).toFloat()
        setStroke(ctx.px(1),0xff38383a.toInt())
    })
    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(0xffffbd65.toInt())
    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(0xffd5d5db.toInt())
}

internal fun Activity.mediaAction(label:Int,action:()->Unit)=mediaLabel(15f,true).apply{
    setText(label)
    gravity=Gravity.CENTER
    isFocusable=true
    setPadding(px(12),px(10),px(12),px(10))
    minimumHeight=px(50)
    background=remoteBezel(16)
    setOnClickListener{pulse(Pulse.LIGHT);action()}
}

internal class SeekTools(private val host:Activity,private val tv:AppleTvEndpoint,
                         private val refresh:()->Unit) {
    private val history=SeekSession()
    private var editor:Dialog?=null
    private var opened:NowPlaying?=null
    private val expiry=Runnable{refresh()}
    private val timer=android.os.Handler(android.os.Looper.getMainLooper())
    val busy get()=history.busy
    val canMark get()=history.canMark
    fun update(item:NowPlaying?,enabled:Boolean){
        history.update(item,System.nanoTime())
        if(!enabled || opened?.let{item?.sameItem(it)!=true}==true)close()
    }
    fun close(){
        editor?.dismiss()
        editor=null
        opened=null
    }
    fun stop(){
        close()
        timer.removeCallbacks(expiry)
        history.update(null,System.nanoTime())
    }
    fun undoButton()=host.mediaAction(R.string.seek_undo){
        val item=WidgetPlayback.current(tv)?:return@mediaAction
        val target=history.undo(SystemClock.elapsedRealtime())?:return@mediaAction
        submit(item,target,true)
    }.apply{setTextColor(0xffffbd65.toInt());visibility=View.GONE}

    fun state(label:TextView,enabled:Boolean){
        val time=history.undo(SystemClock.elapsedRealtime())
        label.visibility=if(busy || (time!=null && enabled))View.VISIBLE else View.GONE
        label.isEnabled=!busy
        label.text=when {
            busy->host.getString(R.string.seek_busy)
            time!=null->host.getString(R.string.seek_undo)+"  ·  "+mediaTime(time)
            else->""
        }
    }

    fun seek(item:NowPlaying,target:Double)=submit(item,target,false)
    private fun submit(item:NowPlaying,target:Double,undo:Boolean){
        val caps=WidgetPlayback.capabilities(tv)
        if(!caps.canSeek || caps.item?.sameItem(item)!=true)return
        val request=history.begin(item,target,System.nanoTime(),SystemClock.elapsedRealtime(),undo)?:return
        close()
        refresh()
        WidgetPlayback.seek(tv,item,target){ok->
            if(history.finish(request,ok,SystemClock.elapsedRealtime())){
                if(!ok)Toast.makeText(host,R.string.seek_failed,Toast.LENGTH_SHORT).show()
                timer.removeCallbacks(expiry)
                timer.postDelayed(expiry,6010)
                refresh()
            }
        }
    }

    private fun panel(title:Int,item:NowPlaying,box:LinearLayout,confirm:(()->Unit)?=null){
        close()
        opened=item
        val dialog=AlertDialog.Builder(host,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title).setView(ScrollView(host).apply{addView(box)})
            .setNegativeButton(R.string.cancel,null)
            .apply{if(confirm!=null)setPositiveButton(R.string.ok,null)}.show()
        dialog.styleMediaPanel()
        editor=dialog
        dialog.setOnDismissListener{if(editor===dialog){opened=null;editor=null}}
        if(confirm!=null)dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{confirm()}
    }
    private fun box()=LinearLayout(host).apply{
        orientation=LinearLayout.VERTICAL
        gravity=Gravity.CENTER_HORIZONTAL
        setPadding(host.px(16),host.px(8),host.px(16),host.px(6))
    }

    fun dial(){
        val item=WidgetPlayback.current(tv)?:return
        val initial=item.position()?.toInt()?:return
        val box=box()
        val delta=host.mediaLabel(16f,true).apply{
            text="+00:00"
            gravity=Gravity.CENTER
            setTextColor(0xffffbd65.toInt())
        }
        val wheel=JogWheel(host,initial,checkNotNull(item.duration).toInt()){value->
            val offset=value-initial
            delta.text=(if(offset<0)"−" else "+")+mediaTime(abs(offset).toDouble())
        }
        box.addView(wheel)
        box.addView(delta,MATCH_PARENT,host.px(44))
        panel(R.string.jog,item,box){
            if(wheel.value==initial)close() else seek(item,wheel.value.toDouble())
        }
    }

    fun enter(){
        val item=WidgetPlayback.current(tv)?:return
        val duration=item.duration?:return
        val box=box()
        val field=EditText(host).apply{
            inputType=InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME
            keyListener=DigitsKeyListener.getInstance("0123456789:")
            setRawInputType(InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME)
            hint="00:00  –  "+mediaTime(duration)
            setTextColor(Color.WHITE)
            setHintTextColor(0xffa7a7ad.toInt())
            setSingleLine()
            isSaveEnabled=false
            layoutDirection=View.LAYOUT_DIRECTION_LTR
        }
        box.addView(field,MATCH_PARENT,WRAP_CONTENT)
        fun applyTime(){
            val target=parseTime(field.text.toString(),duration)
            if(target==null)field.error=field.hint else seek(item,target.toDouble())
        }
        panel(R.string.seek_time,item,box,::applyTime)
        field.setOnEditorActionListener{_,_,_->applyTime();true}
        field.requestFocus()
    }

    fun marks(){
        val item=WidgetPlayback.current(tv)?:return
        if(!canMark)return
        val box=box()
        fun rows(){
            box.removeAllViews()
            box.addView(host.mediaAction(R.string.seek_add){
                history.save(System.nanoTime())
                rows()
            },MATCH_PARENT,WRAP_CONTENT)
            for(seconds in history.bookmarks){
                val stamp=mediaTime(seconds.toDouble())
                val row=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL}
                row.addView(host.mediaAction(R.string.seek_position){seek(item,seconds.toDouble())}.apply{
                    text=stamp
                    contentDescription=host.getString(R.string.seek_position)+" "+stamp
                },LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
                row.addView(host.mediaAction(R.string.seek_remove){
                    history.remove(seconds)
                    rows()
                }.apply{
                    text="×";textSize=20f
                    contentDescription=host.getString(R.string.seek_remove)+" "+stamp
                },host.px(52),WRAP_CONTENT)
                box.addView(row,LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{topMargin=host.px(6)})
            }
        }
        rows()
        panel(R.string.seek_marks,item,box)
    }
}
