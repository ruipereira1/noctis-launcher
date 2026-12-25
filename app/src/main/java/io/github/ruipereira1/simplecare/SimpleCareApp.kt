package io.github.ruipereira1.simplecare

import android.app.Application
import io.github.ruipereira1.simplecare.data.InstalledApps
import io.github.ruipereira1.simplecare.data.Repository
import io.github.ruipereira1.simplecare.data.SimpleCareDatabase

class SimpleCareApp : Application() {
    val repository by lazy { Repository(SimpleCareDatabase.create(this)) }
    val installedApps by lazy { InstalledApps(this) }
}
