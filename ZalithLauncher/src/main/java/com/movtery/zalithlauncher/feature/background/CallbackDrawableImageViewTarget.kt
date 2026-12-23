package com.movtery.zalithlauncher.feature.background

import android.graphics.drawable.Drawable
import android.widget.ImageView
import com.bumptech.glide.request.target.DrawableImageViewTarget
import com.bumptech.glide.request.transition.Transition

/** Glide calls these on the UI thread. Never post a delayed drawable update after a reset. */
class CallbackDrawableImageViewTarget(
    imageView: ImageView,
    private val callback: Callback?
) : DrawableImageViewTarget(imageView) {
    override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
        super.onResourceReady(resource, transition)
        callback?.callback(true)
    }

    override fun onLoadFailed(errorDrawable: Drawable?) {
        super.onLoadFailed(errorDrawable)
        callback?.callback(false)
    }

    fun interface Callback {
        fun callback(loaded: Boolean)
    }
}
