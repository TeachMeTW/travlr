package com.example.travlr

import android.app.Application
import com.example.travlr.data.LocationDatabase

class TravlrApplication : Application() {

    val database: LocationDatabase by lazy {
        LocationDatabase.getInstance(this)
    }
}
