package com.tapremote.android

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputFilter
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import kotlin.concurrent.thread

internal fun hasDetailsPairing(host:Activity,tv:AppleTvEndpoint)=
    host.getSharedPreferences("airplay",0).contains(tv.name)

private fun Activity.detailsDialog()=Dialog(this,android.R.style.Theme_Material_NoActionBar).apply {
    setOwnerActivity(this@detailsDialog)
    window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    val decor=this@detailsDialog.window.decorView
    val listener=object:View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v:View){}
        override fun onViewDetachedFromWindow(v:View){dismiss()}
    }
    setOnShowListener { decor.addOnAttachStateChangeListener(listener) }
    window?.decorView?.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v:View){}
        override fun onViewDetachedFromWindow(v:View){decor.removeOnAttachStateChangeListener(listener)}
    })
}

private fun Activity.detailCard()=LinearLayout(this).apply{
    orientation=LinearLayout.VERTICAL
    gravity=Gravity.CENTER_HORIZONTAL
    setPadding(px(18),px(20),px(18),px(20))
    background=GradientDrawable().apply{
        cornerRadius=px(24).toFloat()
        setColor(0xff151517.toInt())
        setStroke(px(1),0xff28282b.toInt())
    }
}

internal fun Welcome.playbackIntro(host:Activity,tv:AppleTvEndpoint,paired:Boolean,
                                   pairedNow:()->Unit,finish:()->Unit){
    add(RemoteIcon(host,if(paired)"check" else "tv",50f).apply{
        currentColor=if(paired)0xff67d894.toInt() else Color.WHITE
    },0,host.px(68))
    heading(R.string.widget_details)
    add(label(host.getString(R.string.widget_help)),12)
    add(host.detailCard().apply{
        addView(label(tv.name,18f,Color.WHITE,true))
        addView(label(host.getString(if(paired)R.string.details_paired else R.string.detail_unpaired),
            14f,if(paired)0xff67d894.toInt() else 0xffb0b0b8.toInt()).apply{setPadding(0,host.px(6),0,0)})
    },24)
    if(paired)action(R.string.setup_done,finish)
    else {
        add(label(host.getString(R.string.details_optional),14f),18)
        action(R.string.details_pair){requestCode(host,tv,pairedNow)}
    }
}

internal fun authorizeDetails(host:Activity,tv:AppleTvEndpoint){
    val ctx=host.applicationContext
    val dialog=host.detailsDialog()
    val page=Welcome(host,0,back={dialog.dismiss()})
    dialog.setContentView(page)
    if(!hasDetailsPairing(host,tv)){
        page.playbackIntro(host,tv,false,{
            dialog.dismiss()
            authorizeDetails(host,tv)
        },{dialog.dismiss()})
        dialog.show()
        return
    }
    page.heading(R.string.widget_details)
    page.add(page.label(tv.name,16f,Color.WHITE,true),8)
    val status=page.label("",14f)
    page.add(status,6)
    val card=host.detailCard()
    fun line(size:Float,bright:Boolean=false)=page.label("",size,
        if(bright)Color.WHITE else 0xffc5c7cd.toInt(),bright).apply{
        setPadding(0,host.px(4),0,host.px(4))
        card.addView(this,MATCH_PARENT,WRAP_CONTENT)
    }
    val art=ImageView(host).apply{
        scaleType=ImageView.ScaleType.FIT_CENTER
        visibility=View.GONE
        card.addView(this,MATCH_PARENT,host.px(136))
    }
    val title=line(19f,true)
    val author=line(14f)
    val source=line(14f)
    val progress=ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal).apply{
        max=1000
        progressDrawable=host.getDrawable(R.drawable.widget_progress)
        card.addView(this,LinearLayout.LayoutParams(MATCH_PARENT,host.px(4)).apply{
            topMargin=host.px(12);bottomMargin=host.px(6)
        })
    }
    val clock=line(14f)
    page.add(card,20)
    page.add(page.label(host.getString(R.string.widget_help),14f))
    val retry=page.button(host.getString(R.string.retry)){WidgetPlayback.restart(ctx)}
    page.add(retry,18)
    val confirm=host.detailCard().apply{visibility=View.GONE}
    val unlink=page.button(host.getString(R.string.details_unlink)){}.apply{background=null;setTextColor(0xffff736e.toInt())}
    unlink.setOnClickListener {
        unlink.visibility=View.GONE
        retry.visibility=View.GONE
        confirm.visibility=View.VISIBLE
        confirm.post { confirm.requestRectangleOnScreen(android.graphics.Rect(0,0,confirm.width,confirm.height)) }
    }
    page.add(unlink,8)
    confirm.addView(page.label(host.getString(R.string.details_optional),14f))
    confirm.addView(page.button(host.getString(R.string.details_unlink)){
        if(DeviceKeys(ctx,true).forget(tv.name)){
            dialog.dismiss()
            WidgetPlayback.restart(ctx)
        }else Toast.makeText(host,R.string.forget_failed,Toast.LENGTH_SHORT).show()
    }.apply{setTextColor(0xffff736e.toInt())},MATCH_PARENT,WRAP_CONTENT)
    confirm.addView(page.button(host.getString(R.string.cancel)){
        confirm.visibility=View.GONE
        retry.visibility=View.VISIBLE
        unlink.visibility=View.VISIBLE
    },MATCH_PARENT,WRAP_CONTENT)
    page.add(confirm,0)
    page.action(R.string.setup_done){dialog.dismiss()}
    dialog.show()
    var lastArt:ByteArray?=null
    val timer=object:Runnable{
        override fun run(){
            clock.removeCallbacks(this)
            if(!dialog.isShowing)return
            val item=WidgetPlayback.current(tv)
            val now=item?.position()
            val timing=item?.clock().orEmpty()
            val state=when(item?.playing){
                true->host.getString(R.string.playing)
                false->host.getString(R.string.paused)
                else->""
            }
            clock.text=listOf(state,timing).filter{it.isNotBlank()}.joinToString(" · ").ifBlank{"—"}
            progress.visibility=if(now==null)View.GONE else View.VISIBLE
            if(now!=null)progress.progress=(now*1000/checkNotNull(item.duration)).toInt()
            if(item?.playing==true && now!=null && now<checkNotNull(item.duration))clock.postDelayed(this,1000)
        }
    }
    WidgetPlayback.preview(dialog,ctx){
        val item=WidgetPlayback.current(tv)
        status.text=WidgetPlayback.status(host,tv.name)
        title.text=item?.headline.orEmpty().ifBlank{host.getString(R.string.details_paired)}
        author.text=listOfNotNull(item?.artist,item?.album).filter{it.isNotBlank() && it!=item?.headline}
            .distinct().joinToString(" · ")
        author.visibility=if(author.text.isEmpty())View.GONE else View.VISIBLE
        val provider=item?.provider.orEmpty()
        source.visibility=if(provider.isBlank() || provider==item?.headline)View.GONE else View.VISIBLE
        source.text=host.getString(R.string.detail_source,provider)
        card.visibility=if(item==null)View.GONE else View.VISIBLE
        if(lastArt!==item?.art){
            lastArt=item?.art
            val bitmap=decodeCover(lastArt)?.fittedCover(320)
            art.setImageBitmap(bitmap)
            art.visibility=if(bitmap==null)View.GONE else View.VISIBLE
        }
        timer.run()
    }
}

private fun requestCode(host:Activity,tv:AppleTvEndpoint,paired:()->Unit){
    val ctx=host.applicationContext
    val channel=AirPlayMedia(tv.host)
    val dialog=host.detailsDialog()
    var verifying=false
    val page=Welcome(host,0,back={if(!verifying)dialog.dismiss()})
    dialog.setContentView(page)
    page.add(RemoteIcon(host,"tv",44f),0,host.px(56))
    page.heading(R.string.enter_pairing)
    val status=page.label(host.getString(R.string.connecting_busy))
    status.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
    page.add(status)
    val field=EditText(host).apply{
        keyListener=DigitsKeyListener.getInstance("0123456789٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹")
        setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        isLongClickable=false
        transformationMethod=PasswordTransformationMethod.getInstance()
        filters=arrayOf(InputFilter.LengthFilter(4))
        imeOptions=EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        layoutDirection=View.LAYOUT_DIRECTION_LTR
        textDirection=View.TEXT_DIRECTION_LTR
        isSaveEnabled=false
        importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
        contentDescription=host.getString(R.string.pin_label)
        gravity=Gravity.CENTER
        letterSpacing=0.38f
        textSize=28f
        setTextColor(Color.WHITE)
        hint="○○○○"
        setHintTextColor(0xff77777f.toInt())
        setPadding(host.px(10),host.px(16),host.px(10),host.px(16))
        background=GradientDrawable().apply{
            cornerRadius=host.px(20).toFloat()
            setColor(0xff17171a.toInt())
            setStroke(host.px(1),0xff46464b.toInt())
        }
        visibility=View.GONE
    }
    page.add(field,22)
    val spinner=ProgressBar(host).apply{indeterminateTintList=android.content.res.ColorStateList.valueOf(Color.WHITE)}
    val center=FrameLayout(host).apply{addView(spinner,FrameLayout.LayoutParams(host.px(32),host.px(32),Gravity.CENTER))}
    page.add(center,22)
    val submit=page.button(host.getString(R.string.ok),true){}.apply{visibility=View.GONE}
    page.addView(submit,MATCH_PARENT,WRAP_CONTENT)
    dialog.setOnDismissListener { channel.close();field.text.clear() }
    dialog.show()
    fun live()=dialog.isShowing && !host.isDestroyed && !host.isFinishing
    fun failed(message:Int){
        channel.close()
        if(!live())return
        field.visibility=View.GONE
        center.visibility=View.GONE
        verifying=false
        dialog.setCancelable(true)
        status.setText(message)
        submit.visibility=View.VISIBLE
        submit.text=host.getString(R.string.retry)
        submit.setOnClickListener { dialog.dismiss();requestCode(host,tv,paired) }
    }
    submit.setOnClickListener {
        if(!field.isEnabled)return@setOnClickListener
        if(field.length()!=4){status.setText(R.string.incomplete_pin);return@setOnClickListener}
        val code=field.text.map{it.digitToInt()}.joinToString("")
        field.text.clear()
        field.isEnabled=false
        field.visibility=View.GONE
        submit.visibility=View.GONE
        center.visibility=View.VISIBLE
        verifying=true
        dialog.setCancelable(false)
        status.setText(R.string.pairing)
        host.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken,0)
        thread(isDaemon=true){
            try{
                val credentials=channel.use{it.finish(code)}
                if(!TelevisionList(ctx).selected().matchesTv(tv))throw IllegalStateException()
                DeviceKeys(ctx,true).save(tv.name,credentials)
                host.runOnUiThread{
                    WidgetPlayback.restart(ctx)
                    if(live()){dialog.dismiss();paired()}
                }
            }catch(_:Exception){host.runOnUiThread{failed(R.string.pin_error)}}
        }
    }
    field.setOnEditorActionListener{_,id,_->
        if(id==EditorInfo.IME_ACTION_DONE){submit.performClick();true}else false
    }
    thread(isDaemon=true){
        try{
            channel.begin()
            host.runOnUiThread{
                if(!live()){channel.close();return@runOnUiThread}
                center.visibility=View.GONE
                status.text=host.getString(R.string.pin_prompt,tv.name)
                field.visibility=View.VISIBLE
                submit.visibility=View.VISIBLE
                field.requestFocus()
                field.post{if(live())host.getSystemService(InputMethodManager::class.java).showSoftInput(field,0)}
            }
        }catch(_:Exception){host.runOnUiThread{failed(R.string.no_pin)}}
    }
}
