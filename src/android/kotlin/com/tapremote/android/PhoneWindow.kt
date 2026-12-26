package com.tapremote.android

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager.LayoutParams

/** The page owns the backdrop, including under the system bars. Keep the
 * system icons visible and light on these dark, full-screen phone pages. */
@Suppress("DEPRECATION")
internal fun Window.drawDarkPage() {
    // PhoneWindow needs its decor installed before the insets controller
    // can be accessed, including when called before setContentView().
    val decor=decorView
    setBackgroundDrawable(ColorDrawable(Color.BLACK))
    addFlags(LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    statusBarColor=Color.TRANSPARENT
    navigationBarColor=Color.TRANSPARENT
    if(Build.VERSION.SDK_INT>=28){
        navigationBarDividerColor=Color.TRANSPARENT
        attributes=attributes.apply{
            layoutInDisplayCutoutMode=if(Build.VERSION.SDK_INT>=30)LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    if(Build.VERSION.SDK_INT>=29){
        isStatusBarContrastEnforced=false
        isNavigationBarContrastEnforced=false
    }
    if(Build.VERSION.SDK_INT>=30){
        setDecorFitsSystemWindows(false)
        insetsController?.setSystemBarsAppearance(0,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
    }else{
        decor.systemUiVisibility=(decor.systemUiVisibility and
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()) or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}

internal fun Activity.darkPageDialog()=Dialog(this,android.R.style.Theme_Material_NoActionBar).apply{
    window?.drawDarkPage()
}

// Apply insets to controls once, never to the page background. Use the
// largest overlapping inset so the keyboard and navigation bar don't stack.
@Suppress("DEPRECATION")
internal fun View.padForSystemBars(horizontal:Int=0,top:Int=0,bottom:Int=0,minTop:Int=0) {
    fun pad(left:Int,above:Int,right:Int,below:Int){
        setPadding(horizontal+left,top+maxOf(minTop,above),horizontal+right,bottom+below)
    }
    pad(0,0,0,0)
    setOnApplyWindowInsetsListener{_,insets->
        if(Build.VERSION.SDK_INT>=30){
            val safe=insets.getInsets(WindowInsets.Type.systemBars() or
                WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            pad(safe.left,safe.top,safe.right,safe.bottom)
        }else{
            val cutout=if(Build.VERSION.SDK_INT>=28)insets.displayCutout else null
            pad(maxOf(insets.systemWindowInsetLeft,cutout?.safeInsetLeft?:0),
                maxOf(insets.systemWindowInsetTop,cutout?.safeInsetTop?:0),
                maxOf(insets.systemWindowInsetRight,cutout?.safeInsetRight?:0),
                maxOf(insets.systemWindowInsetBottom,cutout?.safeInsetBottom?:0))
        }
        insets
    }
}
