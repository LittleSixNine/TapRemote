package com.tapremote.android

internal fun testDialFinish(){
    val size=768
    val pixels=DialFinish.pixels(size,3f)
    check(pixels.contentEquals(DialFinish.pixels(size,3f)))
    check(pixels[0]==0 && pixels.last()==0)
    val center=size/2
    fun red(x:Int,y:Int)=pixels[y*size+x] ushr 16 and 255
    check(red(center,100)>red(center,size-101))
    check(red(center,center)<red(center,100))
    // A narrow, nearly uniform area must contain adjacent levels, not a flat band.
    val levels=mutableSetOf<Int>()
    for(y in 94 until 110)for(x in 376 until 392)levels.add(red(x,y))
    check(levels.size in 2..3)
    for(n in listOf(91,238,767)){
        val image=DialFinish.pixels(n,2f)
        check(image.size==n*n && image[n*n/2] ushr 24==255)
    }
}
