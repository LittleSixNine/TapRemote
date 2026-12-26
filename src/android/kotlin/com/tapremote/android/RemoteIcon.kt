package com.tapremote.android

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

/** Use the same orange index on the direction pad and its settings glyph. */
internal fun Canvas.drawDialMarks(ink:Paint, radius:Float, compact:Boolean=false) {
    val color=ink.color
    val width=ink.strokeWidth
    val cap=ink.strokeCap
    val style=ink.style
    val offset=radius*(if(compact) .68f else .76f)
    // Keep the original chord width on the same circle as the three dots.
    val halfAngle=Math.toDegrees(asin(if(compact) .12/.68 else .072/.76)).toFloat()
    ink.style=Paint.Style.STROKE
    ink.strokeWidth=radius*(if(compact) .16f else .055f)
    ink.strokeCap=Paint.Cap.ROUND
    ink.color=0xffffbd65.toInt()
    drawArc(-offset,-offset,offset,offset,270f-halfAngle,2f*halfAngle,false,ink)
    ink.color=color
    ink.style=Paint.Style.FILL
    val dot=radius*(if(compact) .088f else .035f)
    drawCircle(offset,0f,dot,ink)
    drawCircle(-offset,0f,dot,ink)
    drawCircle(0f,offset,dot,ink)
    ink.strokeWidth=width
    ink.strokeCap=cap
    ink.style=style
}

/** Shared 24-unit grid. The parent provides the hit target independently of the glyph. */
internal class RemoteIcon(ctx:Context, kind:String, val sizeDp:Float):View(ctx) {
    var kind=kind
        set(value){field=value;invalidate()}
    init { clipToOutline=true }
    var currentColor=Color.WHITE
        set(value){ field=value;invalidate() }
    var seconds=10
        set(value){ field=value;number=null;invalidate() }
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin=Paint.Join.ROUND
        strokeCap=Paint.Cap.ROUND
    }
    private val path=Path()
    private var number:Path?=null
    var irIndicator=false
        set(value){
            field=value
            if(!value)litUntil=0L
            invalidate()
        }
    private var litUntil=0L
    private var glow:RadialGradient?=null

    fun flashIr(){
        if(!irIndicator || !isEnabled || !isAttachedToWindow)return
        litUntil=android.os.SystemClock.uptimeMillis()+150L
        invalidate()
    }

    // The upper half of the rocker is 59 units high. Keep the lamp 9 units from the top.
    private fun drawIr(c:Canvas){
        val intensity=((litUntil-android.os.SystemClock.uptimeMillis())/150f).coerceIn(0f,1f)
        ink.style=Paint.Style.FILL
        if(intensity>0f){
            if(glow==null)glow=RadialGradient(0f,-20.5f,7f,0x99ff372b.toInt(),0x00ff372b,Shader.TileMode.CLAMP)
            ink.shader=glow
            ink.alpha=(255*intensity).roundToInt()
            c.drawCircle(0f,-20.5f,7f,ink)
            ink.shader=null
            postInvalidateOnAnimation()
        }
        ink.color=Color.rgb(185+(70*intensity).roundToInt(),65+(21*intensity).roundToInt(),57+(17*intensity).roundToInt())
        c.drawCircle(0f,-20.5f,2f,ink)
    }

    private fun Canvas.shape(draw:Path.()->Unit){
        path.rewind()
        path.draw()
        drawPath(path,ink)
    }

    // Centre the ink, not the advance width or the font baseline. Keep digits upright.
    private fun skip(c:Canvas) {
        ink.strokeWidth=1.95f
        c.save()
        if(kind=="next") c.scale(-1f,1f)
        c.drawArc(-9.25f,-8.25f,9.25f,10.25f,-104f,298f,false,ink)
        c.shape { moveTo(.15f,-10.97f);lineTo(-2.24f,-7.98f);lineTo(.75f,-5.59f) }
        c.restore()
        val digits=number ?: Path().apply {
            val text=seconds.toString()
            val font=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface=Typeface.create("sans-serif",Typeface.BOLD)
                textSize=96f
            }
            font.getTextPath(text,0,text.length,0f,0f,this)
            val box=RectF()
            computeBounds(box,true)
            offset(-box.centerX(),-box.centerY())
            transform(Matrix().apply { setScale(.1f,.1f) })
            offset(0f,.95f)
            number=this
        }
        ink.style=Paint.Style.FILL
        c.drawPath(digits,ink)
    }

    override fun onDraw(c:Canvas) {
        super.onDraw(c)
        c.save()
        if(layoutDirection==LAYOUT_DIRECTION_RTL && (kind=="back" || kind=="right"))c.scale(-1f,1f,width/2f,height/2f)
        c.translate(width/2f,height/2f)
        val scale=sizeDp*resources.displayMetrics.density/24f
        c.scale(scale,scale)
        if(irIndicator && kind=="high")drawIr(c)
        ink.color=currentColor
        ink.style=Paint.Style.STROKE
        ink.strokeWidth=2.15f
        ink.pathEffect=null
        when(kind) {
            "previous","next" -> skip(c)
            "timer" -> {
                c.drawCircle(0f,1f,8f,ink)
                c.shape{moveTo(-3f,-10f);lineTo(3f,-10f);moveTo(0f,-10f);lineTo(0f,-7f)
                    moveTo(0f,1f);lineTo(3f,-3f);moveTo(6f,-5f);lineTo(8f,-7f)}
            }
            "night" -> c.shape {
                moveTo(9f,3f);cubicTo(-1f,6f,-6f,-3f,-3f,-9f)
                cubicTo(-14f,-4f,-10f,10f,1f,9f);quadTo(6f,9f,9f,3f)
            }
            "lock" -> {
                c.drawRoundRect(-7.5f,-1f,7.5f,10f,2.5f,2.5f,ink)
                c.shape{moveTo(-4.5f,-1f);lineTo(-4.5f,-5f);cubicTo(-4.5f,-11f,4.5f,-11f,4.5f,-5f)
                    lineTo(4.5f,-1f);moveTo(0f,3f);lineTo(0f,5.5f)}
            }
            "vibration" -> for(i in -2..2){
                val h=9f-abs(i)*3.5f
                c.drawLine(i*4.5f,-h,i*4.5f,h,ink)
            }
            "keyboard" -> {
                c.drawRoundRect(-10f,-7f,10f,7f,2f,2f,ink)
                for(y in listOf(-3f,.5f))for(i in -1..1)c.drawPoint(i*5f,y,ink)
                c.drawLine(-4f,4f,4f,4f,ink)
            }
            "awake" -> {
                c.drawRoundRect(-6f,-10f,6f,10f,2f,2f,ink)
                c.drawLine(-3f,-1f,3f,-1f,ink);c.drawLine(0f,-4f,0f,2f,ink)
                c.drawLine(-1f,7f,1f,7f,ink)
            }
            "dots" -> {ink.strokeWidth=3.3f;for(i in -1..1)c.drawPoint(i*6f,0f,ink)}
            "grip" -> for(i in -1..1)c.drawLine(-7f,i*4f,7f,i*4f,ink)
            "power" -> {
                c.drawArc(-9f,-8.3f,9f,9.7f,-55f,290f,false,ink)
                c.drawLine(0f,-10.5f,0f,-.25f,ink)
            }
            "tv" -> {
                c.drawRoundRect(-10f,-8.5f,10f,5.5f,2.2f,2.2f,ink)
                c.drawLine(-4f,9f,4f,9f,ink)
            }
            "back","right","up","down" -> {
                if(kind=="back"){
                    ink.strokeWidth=3.05f
                    c.shape {moveTo(3.7f,-8.2f);lineTo(-4.5f,0f);lineTo(3.7f,8.2f)}
                }else{
                    c.rotate(when(kind){"down"->180f;"right"->90f;else->0f})
                    ink.strokeWidth=2.65f
                    c.shape{moveTo(-7.2f,3.5f);lineTo(0f,-3.7f);lineTo(7.2f,3.5f)}
                }
            }
            "play","media" -> {
                if(kind=="play")c.translate(4f,0f)
                ink.style=Paint.Style.FILL
                c.shape {
                    moveTo(-10f,-7.1f);quadTo(-10f,-9.3f,-8.15f,-8.1f)
                    lineTo(.95f,-1.18f);quadTo(2.45f,0f,.95f,1.18f)
                    lineTo(-8.15f,8.1f);quadTo(-10f,9.3f,-10f,7.1f);close()
                }
                if(kind=="media"){
                    c.drawRoundRect(3f,-8f,5.6f,8f,1.3f,1.3f,ink)
                    c.drawRoundRect(8f,-8f,10.6f,8f,1.3f,1.3f,ink)
                }
            }
            "pause" -> {
                ink.style=Paint.Style.FILL
                c.drawRoundRect(-6f,-8f,-2f,8f,1.5f,1.5f,ink)
                c.drawRoundRect(2f,-8f,6f,8f,1.5f,1.5f,ink)
            }
            "low","high","mute" -> {
                if(kind=="low")c.translate(2f,0f)
                if(kind=="mute"){
                    c.shape {moveTo(-3.5f,-5f);lineTo(-1f,-7f);lineTo(-1f,-2.5f)}
                    c.shape {moveTo(-7f,-3f);lineTo(-9f,-3f);quadTo(-10f,-3f,-10f,-2f)
                        lineTo(-10f,2f);quadTo(-10f,3f,-9f,3f);lineTo(-6f,3f);lineTo(-1f,7f);lineTo(-1f,3f)}
                    c.drawLine(-9f,-9f,9f,9f,ink)
                    c.shape{moveTo(6f,-6f);quadTo(10f,-2f,8.4f,3.2f)}
                }else{
                    c.shape {moveTo(-9f,-3f);lineTo(-6f,-3f);lineTo(-1f,-7f);lineTo(-1f,7f)
                        lineTo(-6f,3f);lineTo(-9f,3f);quadTo(-10f,3f,-10f,2f)
                        lineTo(-10f,-2f);quadTo(-10f,-3f,-9f,-3f);close()}
                    c.shape{moveTo(3f,-3f);quadTo(6f,0f,3f,3f)}
                    if(kind=="high")c.shape{moveTo(6.4f,-6.1f);quadTo(12.5f,0f,6.4f,6.1f)}
                }
            }
            "gear" -> {
                ink.strokeWidth=1.95f
                ink.pathEffect=CornerPathEffect(1.25f)
                c.shape{
                    repeat(8){ i->
                        for(a in intArrayOf(-16,-10,10,16)){
                            val angle=Math.toRadians(i*45.0+a)
                            val r=if(abs(a)==10)10.6f else 8.55f
                            val x=r*cos(angle).toFloat();val y=r*sin(angle).toFloat()
                            if(i==0 && a== -16)moveTo(x,y) else lineTo(x,y)
                        }
                    }
                    close()
                }
                ink.pathEffect=null
                c.drawCircle(0f,0f,3.5f,ink)
            }
            "ring" -> {
                ink.strokeWidth=1.65f
                c.drawCircle(0f,0f,10f,ink)
                c.drawCircle(0f,0f,3.5f,ink)
                c.drawDialMarks(ink,10f,compact=true)
            }
            "pad" -> {
                ink.strokeWidth=1.65f
                c.shape {
                    moveTo(-10f,0f);lineTo(-10f,-6f);quadTo(-10f,-10f,-6f,-10f)
                    lineTo(6f,-10f);quadTo(10f,-10f,10f,-6f);lineTo(10f,0f)
                }
                c.shape {
                    moveTo(-2f,3f);lineTo(-2f,-4f)
                    arcTo(-2f,-5.8f,1.6f,-2.2f,180f,180f,false)
                    lineTo(1.6f,0f);lineTo(6f,1.5f);quadTo(8f,2f,7.5f,5f)
                    lineTo(6.4f,10f);lineTo(-2f,10f);lineTo(-7f,4f)
                    quadTo(-8f,2.5f,-6.5f,1.6f);quadTo(-5.4f,1f,-2f,3f);close()
                }
                ink.style=Paint.Style.FILL
                ink.color=0xffffbd65.toInt()
                c.drawCircle(-.2f,-4f,2.55f,ink)
            }
            "swipe" -> {
                c.drawLine(-9.5f,-5.5f,9.5f,-5.5f,ink)
                repeat(2){
                    c.shape{moveTo(6f,-9f);lineTo(9.5f,-5.5f);lineTo(6f,-2f)}
                    c.scale(-1f,1f)
                }
                c.drawRoundRect(-3.8f,0f,3.8f,10f,3.8f,3.8f,ink)
            }
            "check" -> {
                ink.strokeWidth=2.8f
                c.shape{moveTo(-8f,0f);lineTo(-2.5f,5.5f);lineTo(8f,-6f)}
            }
            "star" -> {
                ink.style=Paint.Style.FILL
                ink.pathEffect=CornerPathEffect(1.6f)
                c.shape{
                    moveTo(0f,-11f)
                    for(i in 1..9){
                        val angle=PI*i/5
                        val r=if(i%2==0)11f else 5.6f
                        lineTo(r*sin(angle).toFloat(),-r*cos(angle).toFloat())
                    }
                    close()
                }
            }
            "delete","close" -> {
                if(kind=="delete"){
                    c.shape {moveTo(-10f,0f);lineTo(-4f,-7f);lineTo(10f,-7f);lineTo(10f,7f);lineTo(-4f,7f);close()}
                    c.translate(3f,0f)
                }
                val d=if(kind=="delete")2.7f else 6.5f
                c.drawLine(-d,-d,d,d,ink);c.drawLine(-d,d,d,-d,ink)
            }
            "keyboard" -> {
                c.drawRoundRect(-10.5f,-7.5f,10.5f,7.5f,2f,2f,ink)
                for(x in -2..2)for(y in -1..0)c.drawPoint(x*3.5f,y*3.5f,ink)
                c.drawLine(-4.5f,3.5f,4.5f,3.5f,ink)
            }
        }
        c.restore()
    }
}
