package org.bramble.launcher.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import org.bramble.launcher.R
import kotlin.math.max

/** Bundled painted raster artwork, center-cropped without stretching or per-frame decoding. */
class WoodlandDrawable(resources: Resources) : Drawable() {
    private val bitmap = BitmapFactory.decodeResource(resources, R.drawable.woodland_painted,
        BitmapFactory.Options().apply { inScaled = false })
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val destination = RectF()
    override fun draw(canvas: Canvas) {
        val scale = max(bounds.width().toFloat()/bitmap.width, bounds.height().toFloat()/bitmap.height)
        val width = bitmap.width*scale; val height=bitmap.height*scale
        val left=bounds.exactCenterX()-width/2; val top=bounds.exactCenterY()-height/2
        destination.set(left,top,left+width,top+height)
        canvas.drawBitmap(bitmap,null,destination,paint)
    }
    override fun setAlpha(alpha: Int) { paint.alpha=alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter=colorFilter; invalidateSelf() }
    override fun getOpacity() = PixelFormat.OPAQUE
}
