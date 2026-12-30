package app.houseremote.tvapps

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** The screen of House TV Apps, for somebody who opens it on the TV. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)
        // The weights are not in the layout, because Android 8 would ignore them there.
        findViewById<TextView>(R.id.name).fontVariationSettings = "'wght' 600"
        findViewById<TextView>(R.id.what_to_do).fontVariationSettings = "'wght' 500"
    }
}
