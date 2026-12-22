package com.tapless.app

import android.app.Activity

/** Service ko pata rahe ki app ki screen khuli hai ya nahi. */
object UiHook {
    @Volatile var activity: Activity? = null
}
