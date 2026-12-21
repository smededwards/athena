package io.cerebrum.lucian

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class PermissionsRationaleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "Athena reads approved Health Connect data to create a private weekly summary for my Health Tracker. The app does not write health data or share it with anyone other than my configured spreadsheet endpoint."
            textSize = 18f
            setPadding(32, 32, 32, 32)
        })
    }
}
