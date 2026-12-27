package app.houseremote.tvapps

import android.app.Activity
import android.os.Bundle

/** The screen of House TV Apps, for somebody who opens it on the TV. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)
    }
}
