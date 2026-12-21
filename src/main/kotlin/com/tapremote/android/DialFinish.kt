package com.tapremote.android

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/** The deep B palette. Quantize only after lighting and edge coverage are computed. */
internal object DialFinish {
    private const val TILE=32
    private const val MASK=TILE-1
    private const val EDGE_CONTRAST=0.65

    // Toroidal void-and-cluster ranks. The same pixel always gets the same threshold.
    private val thresholds by lazy {
        val count=TILE*TILE
        val energy=DoubleArray(count)
        val occupied=BooleanArray(count)
        val weights=DoubleArray(121){i->
            val x=i%11-5
            val y=i/11-5
            exp(-(x*x+y*y)/4.5)
        }
        fun mark(index:Int,on:Boolean){
            occupied[index]=on
            for(dy in -5..5)for(dx in -5..5){
                val pos=((index/TILE+dy) and MASK)*TILE+((index+dx) and MASK)
                val w=weights[(dy+5)*11+dx+5]
                energy[pos]+=if(on)w else -w
            }
        }
        fun pick(dense:Boolean):Int {
            var best=-1
            for(i in occupied.indices){
                if(occupied[i]!=dense)continue
                if(best<0 || (if(dense)energy[i]>energy[best] else energy[i]<energy[best]))best=i
            }
            return best
        }
        // Start from a sparse, well separated pattern. Rank it by removing clusters,
        // then fill the remaining positions in order of increasing local density.
        val random=java.util.Random(314159L)
        val seed=IntArray(count/8){
            var i=random.nextInt(count)
            while(occupied[i])i=random.nextInt(count)
            mark(i,true)
            i
        }
        for(step in 0 until count){
            val cluster=pick(true)
            mark(cluster,false)
            val hole=pick(false)
            mark(hole,true)
            if(hole==cluster)break
        }
        var next=0
        for(i in occupied.indices)if(occupied[i])seed[next++]=i
        val ranks=DoubleArray(count)
        for(i in seed.indices.reversed()){
            val pos=pick(true)
            ranks[pos]=(i+.5)/count
            mark(pos,false)
        }
        seed.forEach{mark(it,true)}
        for(i in seed.size until count){
            val pos=pick(false)
            ranks[pos]=(i+.5)/count
            mark(pos,true)
        }
        ranks
    }

    private fun mix(a:Int,b:Int,t:Double,noise:Double):Int {
        fun channel(shift:Int):Int {
            val start=(a shr shift) and 255
            val end=(b shr shift) and 255
            return (start+(end-start)*t+noise).toInt()
        }
        return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private fun ramp(distance:Double,stop:Double,a:Int,b:Int,c:Int,noise:Double):Int {
        val first=distance<stop
        val u=if(first)distance/stop else ((distance-stop)/(1-stop)).coerceAtMost(1.0)
        // Blend in smoothstep gently, preserving the original midtone.
        val t=u+.25*(u*u*(3-2*u)-u)
        return if(first)mix(a,b,t,noise) else mix(b,c,t,noise)
    }

    fun pixels(side:Int,density:Float):IntArray {
        require(side in 2..1536 && density>0f)
        val pixels=IntArray(side*side)
        val tile=thresholds
        val radius=side*.5
        val line=density.toDouble()
        for(y in 0 until side){
            val v=(y+.5)/side
            val dy=v-.5
            for(x in 0 until side){
                val u=(x+.5)/side
                val dx=u-.5
                val r=sqrt(dx*dx+dy*dy)*side
                if(r>=radius+.5)continue
                val center=r<radius*.5
                val lx=if(center)dx*2+.32 else dx+.31
                val ly=if(center)dy*2+.5 else dy+.62
                val noise=tile[(y and MASK)*TILE+(x and MASK)]
                val distance=sqrt(lx*lx+ly*ly)
                var rgb=if(center)ramp(distance/1.08,.7,0x0e0f11,0x09090c,0x050507,noise)
                    else ramp(distance/1.16,.44,0x17171b,0x101013,0x08090a,noise)
                val edge=radius-r
                val seam=abs(r-radius*.5)
                if(edge<line+.5){
                    val t=((.62*u+.9*v)/1.1944).coerceAtMost(1.0)
                    val rim=if(t<.7)ramp(t/.7,.29/.7,0x4d4e53,0x2a2a30,0x151518,noise)
                        else mix(0x151518,0x2b2b2f,(t-.7)/.3,noise)
                    rgb=mix(rgb,rim,EDGE_CONTRAST*(line+.5-edge).coerceAtMost(1.0),.5)
                }else if(seam<line*.5+.5){
                    val t=(.48*(2*dx+.5)+2*dy+.5)/1.2304
                    val cut=if(t<.8)ramp(t/.8,.625,0x050507,0x060608,0x222327,noise)
                        else mix(0x222327,0x34353a,(t-.8)/.2,noise)
                    rgb=mix(rgb,cut,EDGE_CONTRAST*(line*.5+.5-seam).coerceAtMost(1.0),.5)
                }
                val alpha=((edge+.5).coerceAtMost(1.0)*255+.5).toInt()
                pixels[y*side+x]=(alpha shl 24) or rgb
            }
        }
        return pixels
    }
}
